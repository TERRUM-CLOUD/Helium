package cloud.terrum.helium

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.TrafficStats
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import org.json.JSONObject
import java.net.InetAddress
import java.text.DecimalFormat

class HeliumVpnService : VpnService() {
    private var tun: ParcelFileDescriptor? = null
    private var coreStarted = false
    private val handler = Handler(Looper.getMainLooper())
    private var lastRx = -1L
    private var lastTx = -1L
    private var lastSampleAt = 0L
    private var downloadBps = 0L
    private var uploadBps = 0L
    private var connectionStartedAt = 0L
    private val downloadHistory = mutableListOf<Float>()
    private val uploadHistory = mutableListOf<Float>()
    private var profileLabel = "Helium"
    private val statsTicker = object : Runnable {
        override fun run() {
            sampleTraffic()
            updateNotification("Подключено · $profileLabel")
            handler.postDelayed(this, STATS_INTERVAL_MS)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val command = intent ?: return START_NOT_STICKY
        when (command.action) {
            ACTION_START -> {
                startForeground(NOTIFICATION_ID, buildNotification("Подготовка VPN-соединения"))
                Thread {
                    runCatching {
                        startTunnel(
                            command.getStringExtra(EXTRA_RAW).orEmpty(),
                            command.getStringExtra(EXTRA_ENGINE_CONFIG),
                            command.getStringExtra(EXTRA_NAME).orEmpty()
                        )
                    }.onFailure { error ->
                        Log.e("HeliumVpn", "VPN startup failed", error)
                        stopCoreAndTun()
                        val root = generateSequence(error) { it.cause }.lastOrNull()
                        val detail = (root?.message ?: error.message ?: error.javaClass.simpleName)
                            .replace(Regex("[\\r\\n]+"), " ").take(700)
                        publishState("ERROR", "Не удалось запустить VPN: $detail")
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf(startId)
                    }
                }.start()
            }
            ACTION_STOP -> {
                handler.removeCallbacks(statsTicker)
                Thread {
                    stopCoreAndTun()
                    publishState("DISCONNECTED", "Соединение остановлено")
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf(startId)
                }.start()
            }
        }
        return START_NOT_STICKY
    }

    private fun startTunnel(raw: String, engineConfig: String?, profileName: String) {
        profileLabel = profileName.ifBlank { "Helium" }
        getSharedPreferences("helium_vpn", MODE_PRIVATE).edit().putString("selected_profile_name", profileLabel).apply()
        if (raw.isBlank()) throw IllegalArgumentException("Профиль пуст")
        if (tun != null || coreStarted) stopCoreAndTun()
        publishState("CONNECTING", "Подготавливаем геоданные Xray…")
        val assetDir = XrayGeoData.ensure(this).absolutePath
        publishState("CONNECTING", "Создаём VPN-туннель…")

        val builder = Builder()
            .setSession("Helium · $profileLabel")
            .setMtu(1500)
            .addAddress("172.19.0.1", 30)
            .addRoute(InetAddress.getByName("0.0.0.0"), 0)
            .addDnsServer(InetAddress.getByName(XrayConfigFactory.androidDnsServer(raw, engineConfig)))
            .addAddress("fdfe:dcba:9876::1", 126)
            .addRoute(InetAddress.getByName("::"), 0)
        applyAppRouting(builder)
        tun = builder.establish() ?: throw IllegalStateException("Android не выдал TUN-интерфейс. Проверьте разрешение VPN.")

        val fd = tun!!.fd
        XrayBridge.registerDialerController(this)
        val config = XrayConfigFactory.forTunnel(raw, engineConfig, fd, assetDir)
        XrayBridge.setDns(this, XrayConfigFactory.dnsAddress(config))
        XrayBridge.invoke("runXray", JSONObject().put("xrayJson", config))
        coreStarted = true
        connectionStartedAt = SystemClock.elapsedRealtime()
        lastRx = TrafficStats.getUidRxBytes(android.os.Process.myUid())
        lastTx = TrafficStats.getUidTxBytes(android.os.Process.myUid())
        lastSampleAt = connectionStartedAt
        downloadBps = 0L
        uploadBps = 0L
        downloadHistory.clear(); uploadHistory.clear()
        publishState("CONNECTED", "VPN-туннель запущен · $profileLabel")
        updateNotification("Подключено · $profileLabel")
        handler.removeCallbacks(statsTicker)
        handler.postDelayed(statsTicker, STATS_INTERVAL_MS)
    }

    /**
     * Per-app routing (Settings → Маршрутизация по приложениям):
     *  - include: only the selected apps use the VPN (Helium itself is never added, so it stays outside);
     *  - exclude / all: everything uses the VPN except the selected apps and Helium itself.
     * Keeping Helium outside the tunnel lets latency probes and subscription updates go out directly.
     */
    private fun applyAppRouting(builder: Builder) {
        val prefs = getSharedPreferences("helium_vpn", MODE_PRIVATE)
        val mode = prefs.getString("routing_mode", "all") ?: "all"
        val apps = (prefs.getStringSet("routing_apps", emptySet()) ?: emptySet()).filter { it != packageName }
        if (mode == "include" && apps.isNotEmpty()) {
            var added = 0
            apps.forEach { pkg -> if (runCatching { builder.addAllowedApplication(pkg) }.isSuccess) added++ }
            if (added > 0) return
        }
        if (mode == "exclude") apps.forEach { pkg -> runCatching { builder.addDisallowedApplication(pkg) } }
        runCatching { builder.addDisallowedApplication(packageName) }
    }

    private fun sampleTraffic() {
        if (!coreStarted) return
        val now = SystemClock.elapsedRealtime()
        val rx = TrafficStats.getUidRxBytes(android.os.Process.myUid())
        val tx = TrafficStats.getUidTxBytes(android.os.Process.myUid())
        val elapsed = (now - lastSampleAt).coerceAtLeast(1L)
        if (rx >= 0 && lastRx >= 0) downloadBps = ((rx - lastRx).coerceAtLeast(0L) * 1000L) / elapsed
        if (tx >= 0 && lastTx >= 0) uploadBps = ((tx - lastTx).coerceAtLeast(0L) * 1000L) / elapsed
        lastRx = rx; lastTx = tx; lastSampleAt = now
        pushHistory(downloadHistory, downloadBps.toFloat())
        pushHistory(uploadHistory, uploadBps.toFloat())
    }

    private fun pushHistory(history: MutableList<Float>, value: Float) {
        history.add(value)
        while (history.size > HISTORY_SIZE) history.removeAt(0)
    }

    private fun stopCoreAndTun() {
        handler.removeCallbacks(statsTicker)
        if (coreStarted) runCatching { XrayBridge.invoke("stopXray") }
        coreStarted = false
        XrayBridge.resetDns()
        runCatching { tun?.close() }
        tun = null
    }

    override fun onRevoke() {
        handler.removeCallbacks(statsTicker)
        Thread {
            stopCoreAndTun()
            publishState("DISCONNECTED", "Разрешение VPN отозвано")
            stopSelf()
        }.start()
        super.onRevoke()
    }

    override fun onDestroy() {
        handler.removeCallbacks(statsTicker)
        stopCoreAndTun()
        if (currentState != "ERROR") currentState = "DISCONNECTED"
        super.onDestroy()
    }

    private fun publishState(state: String, message: String) {
        currentState = state
        getSharedPreferences("helium_vpn", MODE_PRIVATE).edit().putString("state", state).apply()
        sendBroadcast(Intent(ACTION_STATE).setPackage(packageName)
            .putExtra(EXTRA_STATE, state).putExtra(EXTRA_MESSAGE, message))
        runCatching { android.service.quicksettings.TileService.requestListeningState(
            this, android.content.ComponentName(this, HeliumTileService::class.java)
        ) }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Helium VPN", NotificationManager.IMPORTANCE_LOW)
            channel.description = "Состояние VPN и статистика трафика"
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        createChannel()
        val openApp = PendingIntent.getActivity(
            this, 7402,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 7403,
            Intent(this, HeliumVpnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val switchServer = PendingIntent.getActivity(
            this, 7404,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("open_profiles", true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val elapsed = if (connectionStartedAt > 0L) formatDuration((SystemClock.elapsedRealtime() - connectionStartedAt) / 1000L) else "—"
        val download = formatRate(downloadBps)
        val upload = formatRate(uploadBps)
        val compact = RemoteViews(packageName, R.layout.notification_collapsed).apply {
            setTextViewText(R.id.notification_status, if (coreStarted) "ПОДКЛЮЧЕНО" else text.uppercase())
            setTextViewText(R.id.notification_server, profileLabel)
            setTextViewText(R.id.notification_download, "↓ $download")
            setTextViewText(R.id.notification_upload, "↑ $upload")
        }
        val expanded = RemoteViews(packageName, R.layout.notification_expanded).apply {
            setTextViewText(R.id.notification_status, if (coreStarted) "ПОДКЛЮЧЕНО" else text.uppercase())
            setTextViewText(R.id.notification_server, profileLabel)
            setTextViewText(R.id.notification_uptime, "СЕАНС  $elapsed")
            setTextViewText(R.id.notification_download, download)
            setTextViewText(R.id.notification_upload, upload)
            setTextViewText(R.id.notification_connection, if (coreStarted) "Защищённое соединение активно" else text)
            setImageViewBitmap(R.id.notification_graph, buildTrafficGraph())
            setOnClickPendingIntent(R.id.notification_open, openApp)
            setOnClickPendingIntent(R.id.notification_switch, switchServer)
            setOnClickPendingIntent(R.id.notification_disconnect, stop)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_helium)
            .setContentTitle("Helium VPN · ${if (coreStarted) "Подключено" else "Подготовка"}")
            .setContentText("$profileLabel  ·  ↓ $download  ·  ↑ $upload")
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setCustomContentView(compact)
            .setCustomBigContentView(expanded)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .addAction(0, "Сменить сервер", switchServer)
            .addAction(0, "Отключить", stop)
            .build()
    }

    private fun buildTrafficGraph(): android.graphics.Bitmap {
        val width = 720; val height = 150
        val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val grid = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(35, 180, 210, 200); strokeWidth = 1f
        }
        for (i in 1..3) canvas.drawLine(0f, height * i / 4f, width.toFloat(), height * i / 4f, grid)
        val maxValue = (downloadHistory.maxOrNull() ?: 0f).coerceAtLeast(uploadHistory.maxOrNull() ?: 0f).coerceAtLeast(1f)
        fun drawSeries(values: List<Float>, color: Int) {
            if (values.size < 2) return
            val path = android.graphics.Path()
            values.forEachIndexed { index, value ->
                val x = index.toFloat() / (HISTORY_SIZE - 1) * width
                val y = height - 12f - (value / maxValue) * (height - 24f)
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color; style = android.graphics.Paint.Style.STROKE; strokeWidth = 5f
                strokeCap = android.graphics.Paint.Cap.ROUND; strokeJoin = android.graphics.Paint.Join.ROUND
            }
            canvas.drawPath(path, paint)
        }
        drawSeries(downloadHistory.toList(), android.graphics.Color.rgb(91, 214, 190))
        drawSeries(uploadHistory.toList(), android.graphics.Color.rgb(166, 132, 235))
        return bitmap
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun formatRate(bytesPerSecond: Long): String {
        val value = bytesPerSecond.toDouble()
        return when {
            value >= 1_000_000 -> "${DecimalFormat("0.0").format(value / 1_000_000)} MB/s"
            value >= 1_000 -> "${DecimalFormat("0").format(value / 1_000)} KB/s"
            else -> "${bytesPerSecond} B/s"
        }
    }

    private fun formatDuration(seconds: Long): String {
        val h = seconds / 3600; val m = (seconds % 3600) / 60; val s = seconds % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
    }

    companion object {
        /**
         * Live VPN state of this process. It starts as DISCONNECTED every time the process starts,
         * so a reboot, an app update or a killed process can never show a stale "connected" state.
         */
        @Volatile
        var currentState: String = "DISCONNECTED"

        const val ACTION_START = "cloud.terrum.helium.action.START_VPN"
        const val ACTION_STOP = "cloud.terrum.helium.action.STOP_VPN"
        const val ACTION_STATE = "cloud.terrum.helium.action.VPN_STATE"
        const val EXTRA_RAW = "profile_raw"
        const val EXTRA_ENGINE_CONFIG = "profile_engine_config"
        const val EXTRA_NAME = "profile_name"
        const val EXTRA_STATE = "vpn_state"
        const val EXTRA_MESSAGE = "vpn_message"
        private const val CHANNEL_ID = "helium_vpn_channel"
        private const val NOTIFICATION_ID = 7401
        private const val STATS_INTERVAL_MS = 2000L
        private const val HISTORY_SIZE = 36
    }
}
