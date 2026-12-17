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
    private var paused = false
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
                paused = false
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
            ACTION_TOGGLE_PAUSE -> togglePause()
            ACTION_PING -> pingCurrentProfile()
            ACTION_NEXT_PROFILE -> switchProfile(command.getIntExtra(EXTRA_DIRECTION, 1))
            ACTION_SELECT_PROFILE -> selectProfileById(command.getStringExtra(EXTRA_SELECT_PROFILE_ID).orEmpty())
        }
        return START_NOT_STICKY
    }

    private fun togglePause() {
        val prefs = getSharedPreferences("helium_vpn", MODE_PRIVATE)
        if (coreStarted) {
            paused = true
            stopCoreAndTun()
            publishState("PAUSED", "VPN поставлен на паузу")
            updateNotification("Пауза")
        } else if (paused) {
            val raw = prefs.getString("selected_profile_raw", null).orEmpty()
            if (raw.isBlank()) { updateNotification("Нет профиля для возобновления"); return }
            val engine = prefs.getString("selected_profile_engine", "")
            val name = prefs.getString("selected_profile_name", "Helium") ?: "Helium"
            paused = false
            Thread {
                runCatching { startTunnel(raw, engine, name); publishState("CONNECTED", "VPN возобновлён") }
                    .onFailure { error -> paused = true; publishState("ERROR", "Не удалось возобновить VPN: ${error.message}") }
            }.start()
        }
    }

    private fun pingCurrentProfile() {
        val prefs = getSharedPreferences("helium_vpn", MODE_PRIVATE)
        val raw = prefs.getString("selected_profile_raw", null).orEmpty()
        if (raw.isBlank()) { updateNotification("Нет выбранного профиля"); return }
        Thread {
            val name = prefs.getString("selected_profile_name", "Helium") ?: "Helium"
            updateNotification("Проверяем пинг · $name")
            runCatching {
                val profile = Profile(name = name, address = "", protocol = "", raw = raw,
                    engineConfig = prefs.getString("selected_profile_engine", ""))
                val assets = XrayGeoData.ensure(this).absolutePath
                runBlocking { PingClient.test(this@HeliumVpnService, listOf(profile), assets,
                    prefs.getInt("ping_timeout_seconds", 5).coerceIn(2, 15),
                    pingType = prefs.getString("ping_type", "http") ?: "http",
                    pingTarget = resolvePingTarget(prefs, raw),
                    httpMethod = prefs.getString("ping_http_method", "HEAD") ?: "HEAD") }.firstOrNull()
            }.onSuccess { result ->
                updateNotification(if (result?.success == true) "Пинг · ${result.delayMs} мс" else "Пинг не прошёл")
            }.onFailure { updateNotification("Ошибка пинга · ${it.message ?: "нет ответа"}") }
        }.start()
    }

    private fun resolvePingTarget(prefs: android.content.SharedPreferences, raw: String): String {
        val source = prefs.getString("ping_source", "custom") ?: "custom"
        if (source != "subscription") return prefs.getString("ping_target", "https://cp.cloudflare.com/") ?: "https://cp.cloudflare.com/"
        val engine = prefs.getString("selected_profile_engine", null)
        val root = runCatching { JSONObject(engine ?: "{}") }.getOrDefault(JSONObject())
        val candidates = listOf("pingTarget", "pingUrl", "testUrl", "urlTest")
        for (key in candidates) root.optString(key).takeIf { it.startsWith("https://", true) }?.let { return it }
        return prefs.getString("ping_target", "https://cp.cloudflare.com/") ?: "https://cp.cloudflare.com/"
    }

    private fun selectProfileById(profileId: String) {
        val next = loadMonitorProfiles().firstOrNull { it.id == profileId }
        if (next == null) { updateNotification("Профиль не найден"); return }
        val prefs = getSharedPreferences("helium_vpn", MODE_PRIVATE)
        prefs.edit().putString("selected_profile_id", next.id).putString("selected_profile_raw", next.raw)
            .putString("selected_profile_engine", next.engineConfig ?: "").putString("selected_profile_name", next.name).apply()
        if (!coreStarted && !paused) { profileLabel = next.name; publishState(currentState, "Выбран ${next.name}", next.id); updateNotification("Выбран ${next.name}"); return }
        paused = false
        Thread {
            runCatching { startTunnel(next.raw, next.engineConfig, next.name); publishState("CONNECTED", "Переключено на ${next.name}", next.id) }
                .onFailure { publishState("ERROR", "Не удалось переключить сервер: ${it.message}") }
        }.start()
    }

    private fun switchProfile(direction: Int) {
        val profiles = loadMonitorProfiles()
        if (profiles.isEmpty()) { updateNotification("Нет сохранённых серверов"); return }
        val prefs = getSharedPreferences("helium_vpn", MODE_PRIVATE)
        val current = prefs.getString("selected_profile_id", null)
        val index = profiles.indexOfFirst { it.id == current }
        val next = profiles[(if (index < 0) 0 else (index + direction).mod(profiles.size))]
        selectProfileById(next.id)
    }

    private fun vpnPrefsForDns() = getSharedPreferences("helium_vpn", MODE_PRIVATE)

    private fun applyDnsPreference(source: String, prefs: android.content.SharedPreferences): String {
        val mode = prefs.getString("dns_mode", "subscription") ?: "subscription"
        if (mode == "subscription") return source
        val servers = when (mode) {
            "cloudflare" -> listOf("1.1.1.1", "1.0.0.1")
            "google" -> listOf("8.8.8.8", "8.8.4.4")
            "custom" -> (prefs.getString("dns_custom", "1.1.1.1") ?: "1.1.1.1")
                .split(",").map { it.trim() }.filter { it.isNotBlank() }
            else -> emptyList()
        }
        require(servers.isNotEmpty()) { "Укажите хотя бы один DNS-сервер" }
        val root = JSONObject(source)
        val dns = root.optJSONObject("dns") ?: JSONObject()
        dns.put("servers", JSONArray(servers))
        root.put("dns", dns)
        return root.toString()
    }

    private fun startTunnel(raw: String, engineConfig: String?, profileName: String) {
        paused = false
        profileLabel = profileName.ifBlank { "Helium" }
        getSharedPreferences("helium_vpn", MODE_PRIVATE).edit().putString("selected_profile_name", profileLabel).apply()
        if (raw.isBlank()) throw IllegalArgumentException("Профиль пуст")
        if (tun != null || coreStarted) stopCoreAndTun()
        publishState("CONNECTING", "Подготавливаем геоданные Xray…")
        val assetDir = XrayGeoData.ensure(this).absolutePath
        publishState("CONNECTING", "Создаём VPN-туннель…")

        val tunnelMode = getSharedPreferences("helium_vpn", MODE_PRIVATE).getString("tunnel_mode", "dual") ?: "dual"
        val tunnelMtu = getSharedPreferences("helium_vpn", MODE_PRIVATE).getInt("tunnel_mtu", 1500).coerceIn(1280, 9000)
        val builder = Builder().setSession("Helium · $profileLabel").setMtu(tunnelMtu)
        if (tunnelMode != "ipv6") {
            builder.addAddress("172.19.0.1", 30).addRoute(InetAddress.getByName("0.0.0.0"), 0)
        }
        if (tunnelMode != "ipv4") {
            builder.addAddress("fdfe:dcba:9876::1", 126).addRoute(InetAddress.getByName("::"), 0)
        }
        val dnsMode = vpnPrefsForDns().getString("dns_mode", "subscription") ?: "subscription"
        val customDns = when (dnsMode) {
            "cloudflare" -> "1.1.1.1"
            "google" -> "8.8.8.8"
            "custom" -> vpnPrefsForDns().getString("dns_custom", "1.1.1.1")?.split(",")?.firstOrNull()?.trim().orEmpty()
            else -> ""
        }
        val systemDns = if (tunnelMode == "ipv6") "2606:4700:4700::1111" else customDns.takeIf { it.isNotBlank() } ?: XrayConfigFactory.androidDnsServer(raw, engineConfig)
        builder.addDnsServer(InetAddress.getByName(systemDns))
        applyAppRouting(builder)
        tun = builder.establish() ?: throw IllegalStateException("Android не выдал TUN-интерфейс. Проверьте разрешение VPN.")

        val fd = tun!!.fd
        XrayBridge.registerDialerController(this)
        val vpnPrefs = getSharedPreferences("helium_vpn", MODE_PRIVATE)
        var config = XrayConfigFactory.forTunnel(
            raw, engineConfig, fd, assetDir,
            muxEnabled = vpnPrefs.getBoolean("mux_enabled", false),
            muxConcurrency = vpnPrefs.getInt("mux_concurrency", 8),
            xudpConcurrency = vpnPrefs.getInt("xudp_concurrency", 16),
            xudpProxyUDP443 = vpnPrefs.getString("mux_udp443", "allow") ?: "allow",
            tcpFastOpen = vpnPrefs.getBoolean("tcp_fast_open", false),
            tunnelMtu = tunnelMtu,
            tcpFragmentEnabled = vpnPrefs.getBoolean("tcp_fragment_enabled", false),
            fragmentPackets = vpnPrefs.getString("tcp_fragment_packets", "tlshello") ?: "tlshello",
            fragmentLengths = vpnPrefs.getString("tcp_fragment_lengths", "3-5,6-8,10-20") ?: "3-5,6-8,10-20",
            fragmentDelays = vpnPrefs.getString("tcp_fragment_delays", "10-20") ?: "10-20",
            udpNoiseEnabled = vpnPrefs.getBoolean("udp_noise_enabled", false),
            noiseBytes = vpnPrefs.getString("udp_noise_bytes", "8-32") ?: "8-32",
            noiseReset = vpnPrefs.getString("udp_noise_reset", "30-60") ?: "30-60",
            noiseDelay = vpnPrefs.getString("udp_noise_delay", "10-20") ?: "10-20"
        )
        config = applyDnsPreference(config, vpnPrefs)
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
                    val results = runBlocking {
                        PingClient.test(
                            this@HeliumVpnService, profiles, assetDir,
                            prefs.getInt("ping_timeout_seconds", 5).coerceIn(2, 15),
                            batchSize = prefs.getInt("ping_batch_size", 5).coerceIn(1, 20)
                        )
                    }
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
                    val improvementPercent = prefs.getInt("auto_fastest_improvement_percent", 20).coerceIn(5, 80)
                    val shouldSwitch = currentDelay?.let { bestDelay <= it - maxOf(10L, it * improvementPercent / 100L) } ?: true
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
        val vpnPrefs = getSharedPreferences("helium_vpn", MODE_PRIVATE)
        val array = JSONArray(prefs.getString("profiles", "[]"))
        val protocolFilter = vpnPrefs.getString("auto_fastest_protocol", "Все") ?: "Все"
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val raw = item.optString("raw").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val profile = Profile(
                id = item.optString("id"),
                name = item.optString("name", "Server ${index + 1}"),
                address = item.optString("address"),
                protocol = item.optString("protocol"),
                raw = raw,
                sourceId = item.optString("sourceId").takeIf { it.isNotBlank() },
                isSubscription = item.optBoolean("isSubscription"),
                engineConfig = item.optString("engineConfig").takeIf { it.isNotBlank() }
            )
            if (protocolFilter == "Все" || profile.protocol.equals(protocolFilter, true)) profile else null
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
        sendBroadcast(Intent(ACTION_STATE).setPackage(packageName)
            .putExtra(EXTRA_STATE, currentState)
            .putExtra(EXTRA_DOWNLOAD_BPS, downloadBps)
            .putExtra(EXTRA_UPLOAD_BPS, uploadBps))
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
        downloadBps = 0L
        uploadBps = 0L
        downloadHistory.clear(); uploadHistory.clear()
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
            .putExtra(EXTRA_DOWNLOAD_BPS, downloadBps).putExtra(EXTRA_UPLOAD_BPS, uploadBps)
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
        fun servicePendingIntent(request: Int, intent: Intent): PendingIntent =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) PendingIntent.getForegroundService(
                this, request, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            ) else PendingIntent.getService(this, request, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop = servicePendingIntent(7403, Intent(this, HeliumVpnService::class.java).setAction(ACTION_STOP))
        fun serviceAction(request: Int, action: String, direction: Int = 0) = servicePendingIntent(
            request, Intent(this, HeliumVpnService::class.java).setAction(action).putExtra(EXTRA_DIRECTION, direction))
        val ping = PendingIntent.getService(this, 7405,
            Intent(this, HeliumVpnService::class.java).setAction(ACTION_PING),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val pause = serviceAction(7406, ACTION_TOGGLE_PAUSE)
        val previous = serviceAction(7407, ACTION_NEXT_PROFILE, -1)
        val next = serviceAction(7408, ACTION_NEXT_PROFILE, 1)
        val chooseServer = PendingIntent.getActivity(this, 7410,
            Intent(this, NotificationProfilePickerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val elapsed = if (connectionStartedAt > 0L) formatDuration((SystemClock.elapsedRealtime() - connectionStartedAt) / 1000L) else "—"
        val download = formatRate(downloadBps)
        val upload = formatRate(uploadBps)
        val compact = RemoteViews(packageName, R.layout.notification_collapsed).apply {
            setViewVisibility(R.id.notification_status, android.view.View.GONE)
            setImageViewResource(R.id.notification_dot, if (coreStarted && !paused) R.drawable.notification_dot_green else R.drawable.notification_dot)
            setTextViewText(R.id.notification_server, profileLabel)
            setTextViewText(R.id.notification_download, "↓ $download")
            setTextViewText(R.id.notification_upload, "↑ $upload")
            setImageViewResource(R.id.notification_pause, if (paused) R.drawable.ic_notification_play else R.drawable.ic_notification_pause)
            setContentDescription(R.id.notification_pause, if (paused) "Возобновить VPN" else "Поставить VPN на паузу")
            setOnClickPendingIntent(R.id.notification_ping, ping)
            setOnClickPendingIntent(R.id.notification_pause, pause)
            setOnClickPendingIntent(R.id.notification_stop, stop)
            setOnClickPendingIntent(R.id.notification_open, openApp)
        }
        val expanded = RemoteViews(packageName, R.layout.notification_expanded).apply {
            setTextViewText(R.id.notification_status, when { coreStarted -> "ПОДКЛЮЧЕНО"; paused -> "ПАУЗА"; else -> text.uppercase() })
            setTextViewText(R.id.notification_server, profileLabel)
            setTextViewText(R.id.notification_uptime, "СЕАНС  $elapsed")
            setTextViewText(R.id.notification_download, download)
            setTextViewText(R.id.notification_upload, upload)
            setTextViewText(R.id.notification_connection, when { coreStarted -> "Защищённое соединение активно"; paused -> "Туннель приостановлен"; else -> text })
            setImageViewBitmap(R.id.notification_graph, buildTrafficGraph())
            setOnClickPendingIntent(R.id.notification_open, openApp)
            setOnClickPendingIntent(R.id.notification_choose_server, chooseServer)
            setOnClickPendingIntent(R.id.notification_switch, next)
            setOnClickPendingIntent(R.id.notification_disconnect, stop)
            setOnClickPendingIntent(R.id.notification_previous, previous)
            setOnClickPendingIntent(R.id.notification_next, next)
            setTextViewText(R.id.notification_pause, if (paused) "ВОЗОБНОВИТЬ" else "ПАУЗА")
            setOnClickPendingIntent(R.id.notification_pause, pause)
            setOnClickPendingIntent(R.id.notification_ping, ping)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_helium)
            .setContentTitle("Helium VPN · ${when { coreStarted -> "Подключено"; paused -> "Пауза"; else -> "Подготовка" }}")
            .setContentText("$profileLabel  ·  ↓ $download  ·  ↑ $upload")
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setCustomContentView(compact)
            .setCustomBigContentView(expanded)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .addAction(0, if (paused) "Возобновить" else "Пауза", pause)
            .addAction(0, "Пинг", ping)
            .addAction(0, "Отключить", stop)
            .build()
    }

    private fun buildTrafficGraph(): android.graphics.Bitmap {
        val width = 720; val height = 150
        val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val grid = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(42, 170, 180, 192); strokeWidth = 1f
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
        drawSeries(downloadHistory.toList(), android.graphics.Color.rgb(232, 236, 242))
        drawSeries(uploadHistory.toList(), android.graphics.Color.rgb(125, 136, 150))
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
        const val ACTION_TOGGLE_PAUSE = "cloud.terrum.helium.action.TOGGLE_PAUSE"
        const val ACTION_PING = "cloud.terrum.helium.action.PING"
        const val ACTION_NEXT_PROFILE = "cloud.terrum.helium.action.NEXT_PROFILE"
        const val ACTION_SELECT_PROFILE = "cloud.terrum.helium.action.SELECT_PROFILE"
        const val EXTRA_SELECT_PROFILE_ID = "select_profile_id"
        const val EXTRA_DIRECTION = "profile_direction"
        const val ACTION_STATE = "cloud.terrum.helium.action.VPN_STATE"
        const val EXTRA_RAW = "profile_raw"
        const val EXTRA_ENGINE_CONFIG = "profile_engine_config"
        const val EXTRA_NAME = "profile_name"
        const val EXTRA_STATE = "vpn_state"
        const val EXTRA_DOWNLOAD_BPS = "download_bps"
        const val EXTRA_UPLOAD_BPS = "upload_bps"
        const val EXTRA_MESSAGE = "vpn_message"
        const val EXTRA_PROFILE_ID = "vpn_profile_id"
        private const val CHANNEL_ID = "helium_vpn_channel"
        private const val NOTIFICATION_ID = 7401
        private const val STATS_INTERVAL_MS = 2000L
        private const val HISTORY_SIZE = 1800
    }
}
