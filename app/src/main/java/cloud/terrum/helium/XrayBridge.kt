package cloud.terrum.helium

import android.net.VpnService
import org.json.JSONObject
import java.lang.reflect.Proxy
import java.lang.reflect.InvocationTargetException

/** Reflection keeps the UI project compilable before the native libXray.aar is staged. */
internal object XrayBridge {
    private const val PACKAGE = "libXray"
    private var dialerController: Any? = null

    private fun <T> unwrapReflection(block: () -> T): T = try {
        block()
    } catch (error: InvocationTargetException) {
        throw (error.targetException ?: error)
    }

    private fun apiClass() = try {
        Class.forName("$PACKAGE.LibXray")
    } catch (_: ClassNotFoundException) {
        throw IllegalStateException(
            "Не найдена libXray.aar. Сначала соберите нативное ядро по инструкции LIBXRAY_SETUP_RU.md и добавьте app/libs/libXray.aar."
        )
    }

    fun registerDialerController(service: VpnService) {
        val api = apiClass()
        val controllerType = Class.forName("$PACKAGE.DialerController")
        val proxy = Proxy.newProxyInstance(controllerType.classLoader, arrayOf(controllerType)) { _, method, args ->
            when (method.name) {
                "protectFd" -> service.protect((args?.firstOrNull() as? Number)?.toInt() ?: -1)
                "toString" -> "HeliumVpnDialerController"
                "hashCode" -> System.identityHashCode(service)
                "equals" -> false
                else -> null
            }
        }
        dialerController = proxy
        unwrapReflection { api.getMethod("registerDialerController", controllerType).invoke(null, proxy) }
    }

    fun setDns(service: VpnService, endpoint: String) {
        val api = apiClass()
        val controllerType = Class.forName("$PACKAGE.DialerController")
        val proxy = dialerController ?: run {
            registerDialerController(service)
            dialerController!!
        }
        unwrapReflection { api.getMethod("setDNS", controllerType, String::class.java).invoke(null, proxy, endpoint) }
    }

    fun resetDns() {
        runCatching { apiClass().getMethod("resetDNS").invoke(null) }
    }

    fun invoke(methodName: String, payload: JSONObject = JSONObject()): JSONObject {
        val request = JSONObject()
            .put("apiVersion", 3)
            .put("method", methodName)
            .put("payload", payload)
        val raw = unwrapReflection { apiClass().getMethod("invoke", String::class.java).invoke(null, request.toString()) as? String }
            ?: throw IllegalStateException("libXray вернула пустой ответ")
        val response = JSONObject(raw)
        if (!response.optBoolean("success")) {
            throw IllegalStateException(response.optString("error").ifBlank { "Ошибка Xray-core: $methodName" })
        }
        return response.optJSONObject("data") ?: JSONObject()
    }


    data class ProbeResult(val success: Boolean, val delayMs: Long? = null, val error: String? = null)

    /** Validates each profile with testXray, then performs real HTTP HEAD probes through its outbound. */
    fun testProfiles(profiles: List<Profile>, assetDir: String, timeoutSeconds: Int = 8, targetUrl: String = "https://cp.cloudflare.com/", httpMethod: String = "HEAD"): List<ProbeResult> {
        if (profiles.isEmpty()) return emptyList()
        require(targetUrl.startsWith("https://", true)) { "Цель HTTP-проверки должна использовать HTTPS" }
        val prepared = profiles.map { profile ->
            runCatching {
                val config = XrayConfigFactory.forTest(profile.raw, profile.engineConfig, assetDir)
                invoke("testXray", JSONObject().put("xrayJson", config))
                val root = JSONObject(config)
                val outbounds = root.optJSONArray("outbounds") ?: throw IllegalStateException("Нет outbounds")
                val first = (0 until outbounds.length()).mapNotNull { outbounds.optJSONObject(it) }
                    .firstOrNull { it.optString("protocol") !in setOf("freedom", "blackhole", "dns", "loopback") }
                    ?: throw IllegalStateException("Не найден прокси-outbound")
                val tag = first.optString("tag").ifBlank { "proxy" }
                JSONObject().put("xrayJson", config).put("outboundTag", tag)
            }
        }
        val results = MutableList(profiles.size) { ProbeResult(false, error = "Проверка не выполнена") }
        val validIndices = mutableListOf<Int>()
        prepared.forEachIndexed { index, result ->
            result.onSuccess { validIndices += index }
                .onFailure { error -> results[index] = ProbeResult(false, error = error.message ?: "Ошибка проверки конфигурации") }
        }
        validIndices.chunked(5).forEach { group ->
            val configs = org.json.JSONArray()
            group.forEach { index -> configs.put(prepared[index].getOrThrow()) }
            val response = invoke("pingBatch", JSONObject()
                .put("configs", configs)
                .put("timeout", timeoutSeconds)
                .put("url", targetUrl)
                .put("method", httpMethod.uppercase().takeIf { it in setOf("GET", "HEAD") } ?: "HEAD")
                .put("warm", false))
            val batchResults = response.optJSONArray("results")
                ?: throw IllegalStateException("Xray не вернул результаты сетевого теста")
            group.forEachIndexed { localIndex, profileIndex ->
                val item = batchResults.optJSONObject(localIndex)
                if (item == null) {
                    results[profileIndex] = ProbeResult(false, error = "Пустой результат проверки")
                } else {
                    val ok = item.optBoolean("success")
                    val delay = item.optLong("delay").takeIf { ok }
                    results[profileIndex] = ProbeResult(ok, delay, item.optString("error").takeIf { it.isNotBlank() })
                }
            }
        }
        return results
    }

    fun convertShareLinkToConfig(link: String): JSONObject {
        val data = invoke("convertShareLinksToXrayJson", JSONObject().put("text", link))
        val outbounds = data.optJSONArray("outbounds")
            ?: throw IllegalStateException("Xray не смог преобразовать ссылку в outbound")
        if (outbounds.length() == 0) throw IllegalStateException("Ссылка не содержит поддерживаемого outbound")
        val first = outbounds.optJSONObject(0) ?: throw IllegalStateException("Некорректный outbound")
        val tag = first.optString("tag").ifBlank { "proxy" }
        val direct = JSONObject().put("protocol", "freedom").put("tag", "direct")
        return JSONObject()
            .put("log", JSONObject().put("loglevel", "warning"))
            .put("dns", JSONObject().put("servers", org.json.JSONArray().put("1.1.1.1")))
            .put("outbounds", outbounds.put(direct))
            .put("routing", JSONObject().put("domainStrategy", "AsIs")
                .put("rules", org.json.JSONArray().put(JSONObject()
                    .put("type", "field").put("network", "tcp,udp").put("outboundTag", tag))))
    }
}

internal object XrayConfigFactory {
    fun forTunnel(
        raw: String, engineConfig: String?, tunFd: Int, assetDir: String,
        muxEnabled: Boolean = false, muxConcurrency: Int = 8,
        xudpConcurrency: Int = 16, xudpProxyUDP443: String = "allow",
        tcpFastOpen: Boolean = false, tunnelMtu: Int = 1500,
        tcpFragmentEnabled: Boolean = false, fragmentPackets: String = "tlshello",
        fragmentLengths: String = "3-5,6-8,10-20", fragmentDelays: String = "10-20",
        udpNoiseEnabled: Boolean = false, noiseBytes: String = "8-32",
        noiseReset: String = "30-60", noiseDelay: String = "10-20"
    ): String {
        val config = if (!engineConfig.isNullOrBlank()) {
            runCatching { JSONObject(engineConfig) }.getOrElse { throw IllegalArgumentException("Сохранённая Xray-конфигурация повреждена: ${it.message}") }
        } else {
            val trimmed = raw.trim()
            if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
                val parsed = JSONObject(trimmed)
                if (parsed.has("outbounds")) parsed else if (parsed.has("protocol")) {
                    val outbound = parsed
                    JSONObject().put("outbounds", org.json.JSONArray().put(outbound)
                        .put(JSONObject().put("protocol", "freedom").put("tag", "direct")))
                } else throw IllegalArgumentException("В JSON нет outbounds")
            } else {
                XrayBridge.convertShareLinkToConfig(raw)
            }
        }

        val outbounds = config.optJSONArray("outbounds")
            ?: throw IllegalArgumentException("В Xray JSON отсутствует массив outbounds")
        if (outbounds.length() == 0) throw IllegalArgumentException("В профиле нет исходящего подключения")

        // Apply the user's global MUX policy to proxy outbounds only.
        // Direct/block/DNS outbounds must not be multiplexed.
        val concurrency = muxConcurrency.coerceIn(1, 128)
        val xudp = xudpConcurrency.coerceIn(1, 128)
        val udp443 = xudpProxyUDP443.takeIf { it in setOf("reject", "allow", "skip") } ?: "allow"
        fun validRange(raw: String, min: Int, max: Int): Boolean {
            val parts = raw.split('-')
            if (parts.size !in 1..2) return false
            val values = parts.map { it.toIntOrNull() ?: return false }
            return values.all { it in min..max } && (values.size == 1 || values[0] <= values[1])
        }
        for (i in 0 until outbounds.length()) {
            val outbound = outbounds.optJSONObject(i) ?: continue
            val protocol = outbound.optString("protocol").lowercase()
            if (protocol in setOf("freedom", "blackhole", "dns", "loopback")) continue
            if (muxEnabled) {
                outbound.put("mux", JSONObject()
                    .put("enabled", true)
                    .put("concurrency", concurrency)
                    .put("xudpConcurrency", xudp)
                    .put("xudpProxyUDP443", udp443))
            } else {
                outbound.remove("mux")
            }
            val streamSettings = outbound.optJSONObject("streamSettings")
            if (streamSettings != null) {
                val sockopt = streamSettings.optJSONObject("sockopt") ?: JSONObject()
                sockopt.put("tcpFastOpen", tcpFastOpen)
                streamSettings.put("sockopt", sockopt)
                val finalMask = streamSettings.optJSONObject("finalmask") ?: JSONObject()
                if (tcpFragmentEnabled) {
                    val existing = finalMask.optJSONArray("tcp") ?: org.json.JSONArray()
                    val tcpMasks = org.json.JSONArray()
                    for (index in 0 until existing.length()) {
                        val item = existing.optJSONObject(index) ?: continue
                        if (!item.optString("type").equals("fragment", true)) tcpMasks.put(item)
                    }
                    val lengths = fragmentLengths.split(',').map { it.trim() }.filter { validRange(it, 1, 65535) }.ifEmpty { listOf("3-5", "6-8", "10-20") }
                    val delays = fragmentDelays.split(',').map { it.trim() }.filter { validRange(it, 0, 60000) }.ifEmpty { listOf("10-20") }
                    val packets = if (fragmentPackets == "tlshello" || validRange(fragmentPackets, 1, 100)) fragmentPackets else "tlshello"
                    tcpMasks.put(JSONObject().put("type", "fragment").put("settings", JSONObject()
                        .put("packets", packets).put("lengths", org.json.JSONArray(lengths))
                        .put("delays", org.json.JSONArray(delays)).put("maxSplit", "3-6")))
                    finalMask.put("tcp", tcpMasks)
                }
                if (udpNoiseEnabled) {
                    val existing = finalMask.optJSONArray("udp") ?: org.json.JSONArray()
                    val udpMasks = org.json.JSONArray()
                    for (index in 0 until existing.length()) {
                        val item = existing.optJSONObject(index) ?: continue
                        if (!item.optString("type").equals("noise", true)) udpMasks.put(item)
                    }
                    val bytes = noiseBytes.takeIf { validRange(it, 1, 8192) } ?: "8-32"
                    val reset = noiseReset.takeIf { validRange(it, 0, 86400) } ?: "30-60"
                    val delay = noiseDelay.takeIf { validRange(it, 0, 60000) } ?: "10-20"
                    udpMasks.put(JSONObject().put("type", "noise").put("settings", JSONObject()
                        .put("reset", reset).put("noise", org.json.JSONArray().put(JSONObject()
                            .put("rand", bytes).put("randRange", "0-255").put("type", "array").put("delay", delay)))))
                    finalMask.put("udp", udpMasks)
                }
                if ((finalMask.optJSONArray("tcp")?.length() ?: 0) > 0 || (finalMask.optJSONArray("udp")?.length() ?: 0) > 0 || finalMask.has("quicParams")) {
                    streamSettings.put("finalmask", finalMask)
                } else streamSettings.remove("finalmask")
            }
        }

        config.put("inbounds", org.json.JSONArray().put(
            JSONObject()
                .put("port", 0)
                .put("protocol", "tun")
                .put("tag", "helium-tun")
                .put("settings", JSONObject().put("name", "helium0").put("mtu", tunnelMtu.coerceIn(1280, 9000)))
                .put("sniffing", JSONObject()
                    .put("enabled", true)
                    .put("destOverride", org.json.JSONArray().put("http").put("tls").put("quic"))
                    .put("routeOnly", true))
        ))
        val env = config.optJSONObject("env") ?: JSONObject()
        env.put("xray.tun.fd", tunFd.toString())
        env.put("xray.location.asset", assetDir)
        config.put("env", env)
        return config.toString()
    }

    fun forTest(raw: String, engineConfig: String?, assetDir: String): String {
        val config = if (!engineConfig.isNullOrBlank()) {
            runCatching { JSONObject(engineConfig) }.getOrElse { throw IllegalArgumentException("Сохранённая Xray-конфигурация повреждена: ${it.message}") }
        } else {
            val trimmed = raw.trim()
            if (trimmed.startsWith("{")) {
                val parsed = JSONObject(trimmed)
                if (parsed.has("outbounds")) parsed else if (parsed.has("protocol")) {
                    JSONObject().put("outbounds", org.json.JSONArray().put(parsed)
                        .put(JSONObject().put("protocol", "freedom").put("tag", "direct")))
                } else throw IllegalArgumentException("В JSON нет outbounds")
            } else XrayBridge.convertShareLinkToConfig(raw)
        }
        if (config.optJSONArray("outbounds")?.length() == 0 || !config.has("outbounds")) {
            throw IllegalArgumentException("В конфигурации нет исходящего подключения")
        }
        config.remove("inbounds")
        val env = config.optJSONObject("env") ?: JSONObject()
        env.remove("xray.tun.fd")
        env.put("xray.location.asset", assetDir)
        config.put("env", env)
        return config.toString()
    }

    private fun dnsServerAddress(value: Any?): Pair<String, Int>? {
        val raw: String
        val port: Int
        when (value) {
            is String -> { raw = value.trim(); port = 53 }
            is JSONObject -> {
                raw = value.optString("address").trim()
                port = value.optInt("port", 53).takeIf { it in 1..65535 } ?: 53
            }
            else -> return null
        }
        if (raw.isBlank()) return null
        // Xray accepts URI-style DoH/DoT endpoints; these remain in the original
        // dns.servers array, but are not passed to Android's numeric DNS slot.
        if (raw.contains("://")) return null
        val address = raw.substringBefore("/")
        if (address.startsWith("[")) {
            val host = address.substringAfter("[").substringBefore("]")
            val parsedPort = address.substringAfter("]:", "").toIntOrNull()?.takeIf { it in 1..65535 } ?: port
            return host to parsedPort
        }
        val colonCount = address.count { it == ':' }
        if (colonCount == 1) {
            val host = address.substringBefore(":")
            val parsedPort = address.substringAfter(":").toIntOrNull()?.takeIf { it in 1..65535 } ?: port
            return host to parsedPort
        }
        return address to port
    }

    private fun isIpLiteral(host: String): Boolean =
        host.matches(Regex("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}")) || host.contains(":")

    /** Android needs a numeric DNS IP; the complete Xray DNS config is kept unchanged. */
    fun androidDnsServer(raw: String, engineConfig: String?): String {
        val root = runCatching {
            if (!engineConfig.isNullOrBlank()) JSONObject(engineConfig)
            else if (raw.trim().startsWith("{")) JSONObject(raw)
            else JSONObject()
        }.getOrNull() ?: return "1.1.1.1"
        val servers = root.optJSONObject("dns")?.optJSONArray("servers") ?: return "1.1.1.1"
        for (i in 0 until servers.length()) {
            val (host, _) = dnsServerAddress(servers.opt(i)) ?: continue
            if (isIpLiteral(host)) return host
        }
        return "1.1.1.1"
    }

    fun dnsAddress(configJson: String): String {
        val root = JSONObject(configJson)
        val servers = root.optJSONObject("dns")?.optJSONArray("servers") ?: return "1.1.1.1:53"
        for (i in 0 until servers.length()) {
            val (host, port) = dnsServerAddress(servers.opt(i)) ?: continue
            if (host.isNotBlank()) return if (host.contains(":")) "[$host]:$port" else "$host:$port"
        }
        return "1.1.1.1:53"
    }
}
