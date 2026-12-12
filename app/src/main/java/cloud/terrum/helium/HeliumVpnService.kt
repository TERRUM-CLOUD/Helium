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
import org.json.JSONArray
import kotlinx.coroutines.runBlocking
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
    @Volatile private var autoFastestCheckInProgress = false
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
                handler.removeCallbacks(autoFastestTicker)
                getSharedPreferences("helium_vpn", MODE_PRIVATE).edit().putBoolean("auto_fastest_enabled", false).apply()
                Thread {
                    stopCoreAndTun()
                    publishState("DISCONNECTED", "Соединение остановлено")
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf(startId)
                }.start()
            }
            ACTION_CONFIGURE_FASTEST -> scheduleAutoFastestCheck()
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
        val vpnPrefs = getSharedPreferences("helium_vpn", MODE_PRIVATE)
        val config = XrayConfigFactory.forTunnel(
            raw, engineConfig, fd, assetDir,
            muxEnabled = vpnPrefs.getBoolean("mux_enabled", false),
            muxConcurrency = vpnPrefs.getInt("mux_concurrency", 8),
            xudpConcurrency = vpnPrefs.getInt("xudp_concurrency", 16),
            xudpProxyUDP443 = vpnPrefs.getString("mux_udp443", "reject") ?: "reject",
            tcpFastOpen = vpnPrefs.getBoolean("tcp_fast_open", false)
        )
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
        scheduleAutoFastestCheck()
    }

    /** Periodically re-check latency while connected and switch only when improvement is material. */
    private val autoFastestTicker = object : Runnable {
        override fun run() {
            val prefs = getSharedPreferences("helium_vpn", MODE_PRIVATE)
            if (!coreStarted || !prefs.getBoolean("auto_fastest_enabled", false)) return
            if (autoFastestCheckInProgress) {
                scheduleAutoFastestCheck()
                return
            }
            autoFastestCheckInProgress = true
            Thread {
                try {
                    if (!prefs.getBoolean("auto_fastest_enabled", false)) return@Thread
                    val profiles = loadMonitorProfiles()
                    if (profiles.size < 2) return@Thread
                    val assetDir = XrayGeoData.ensure(this@HeliumVpnService).absolutePath
                    val results = runBlocking { PingClient.test(this@HeliumVpnService, profiles, assetDir, 5) }
                    if (!prefs.getBoolean("auto_fastest_enabled", false)) return@Thread
                    val bestIndex = results.indices
                        .filter { results[it].success && results[it].delayMs != null }
                        .minByOrNull { results[it].delayMs!! } ?: return@Thread
                    val currentId = prefs.getString("selected_profile_id", null)
                    val currentIndex = profiles.indexOfFirst { it.id == currentId }
                    if (profiles[bestIndex].id == currentId) return@Thread
                    val bestDelay = results[bestIndex].delayMs ?: return@Thread
                    val currentDelay = results.getOrNull(currentIndex)?.delayMs
                    // Avoid needless server hopping on tiny, noisy latency differences.
                    val shouldSwitch = currentDelay?.let { bestDelay <= it - maxOf(15L, it / 5L) } ?: true
                    if (shouldSwitch) {
                        val best = profiles[bestIndex]
                        val previous = profiles.getOrNull(currentIndex)
                        fun persistProfile(profile: Profile) {
                            prefs.edit()
                                .putString("selected_profile_id", profile.id)
                                .putString("selected_profile_raw", profile.raw)
                                .putString("selected_profile_engine", profile.engineConfig ?: "")
                                .putString("selected_profile_name", profile.name)
                                .apply()
                        }
                        Log.i("HeliumVpn", "Auto-fastest: switching to ${best.name} (${bestDelay} ms)")
                        persistProfile(best)
                        try {
                            startTunnel(best.raw, best.engineConfig, best.name)
                            publishState("CONNECTED", "Автоматически выбран более быстрый сервер · ${best.name} · ${bestDelay} мс", best.id)
                        } catch (switchError: Throwable) {
                            Log.w("HeliumVpn", "Auto-fastest switch failed; restoring previous profile", switchError)
                            if (previous != null) {
                                persistProfile(previous)
                                startTunnel(previous.raw, previous.engineConfig, previous.name)
                                publishState("CONNECTED", "Не удалось переключиться на ${best.name}; восстановлен ${previous.name}", previous.id)
                            } else throw switchError
                        }
                    }
                } catch (error: Throwable) {
                    Log.w("HeliumVpn", "Auto-fastest check failed", error)
                } finally {
                    autoFastestCheckInProgress = false
                    handler.post { scheduleAutoFastestCheck() }
                }
            }.start()
        }
    }

    private fun scheduleAutoFastestCheck() {
        handler.removeCallbacks(autoFastestTicker)
        val prefs = getSharedPreferences("helium_vpn", MODE_PRIVATE)
        if (!coreStarted || !prefs.getBoolean("auto_fastest_enabled", false)) return
        val minutes = prefs.getInt("auto_fastest_interval_minutes", 5).coerceIn(1, 30)
        handler.postDelayed(autoFastestTicker, minutes * 60_000L)
    }

    private fun loadMonitorProfiles(): List<Profile> = runCatching {
        val prefs = getSharedPreferences("helium_store", MODE_PRIVATE)
        val array = JSONArray(prefs.getString("profiles", "[]"))
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val raw = item.optString("raw").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Profile(
                id = item.optString("id"),
                name = item.optString("name", "Server ${index + 1}"),
                address = item.optString("address"),
                protocol = item.optString("protocol"),
                raw = raw,
                sourceId = item.optString("sourceId").takeIf { it.isNotBlank() },
                isSubscription = item.optBoolean("isSubscription"),
                engineConfig = item.optString("engineConfig").takeIf { it.isNotBlank() }
            )
        }
    }.getOrDefault(emptyList())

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
        handler.removeCallbacks(autoFastestTicker)
        if (coreStarted) runCatching { XrayBridge.invoke("stopXray") }
        coreStarted = false
        XrayBridge.resetDns()
        runCatching { tun?.close() }
        tun = null
    }

    override fun onRevoke() {
        getSharedPreferences("helium_vpn", MODE_PRIVATE).edit().putBoolean("auto_fastest_enabled", false).apply()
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
        handler.removeCallbacks(autoFastestTicker)
        stopCoreAndTun()
        if (currentState != "ERROR") currentState = "DISCONNECTED"
        super.onDestroy()
    }

    private fun publishState(state: String, message: String, profileId: String? = null) {
        currentState = state
        getSharedPreferences("helium_vpn", MODE_PRIVATE).edit().putString("state", state).apply()
        val stateIntent = Intent(ACTION_STATE).setPackage(packageName)
            .putExtra(EXTRA_STATE, state).putExtra(EXTRA_MESSAGE, message)
        if (!profileId.isNullOrBlank()) stateIntent.putExtra(EXTRA_PROFILE_ID, profileId)
        sendBroadcast(stateIntent)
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
        const val ACTION_CONFIGURE_FASTEST = "cloud.terrum.helium.action.CONFIGURE_FASTEST"
        const val ACTION_STATE = "cloud.terrum.helium.action.VPN_STATE"
        const val EXTRA_RAW = "profile_raw"
        const val EXTRA_ENGINE_CONFIG = "profile_engine_config"
        const val EXTRA_NAME = "profile_name"
        const val EXTRA_STATE = "vpn_state"
        const val EXTRA_MESSAGE = "vpn_message"
        const val EXTRA_PROFILE_ID = "vpn_profile_id"
        private const val CHANNEL_ID = "helium_vpn_channel"
        private const val NOTIFICATION_ID = 7401
        private const val STATS_INTERVAL_MS = 2000L
        private const val HISTORY_SIZE = 36
    }
}
