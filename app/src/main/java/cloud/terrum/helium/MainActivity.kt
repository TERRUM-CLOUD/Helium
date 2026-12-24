package cloud.terrum.helium

import android.content.Context
import android.content.Intent
import android.content.ClipData
import android.app.Activity
import android.content.pm.PackageManager
import android.Manifest
import android.os.Build
import android.net.VpnService
import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationCompat
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape as ComposeRoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.drop
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.text.style.TextAlign
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI

/** Theme palette shared by Compose surfaces and controls. */
internal object HeliumPalette {
    var dark by mutableStateOf(true)
    var theme by mutableStateOf("dark")
}
private fun colorLuma(value: Long): Double {
    val r = ((value shr 16) and 0xFF).toDouble(); val g = ((value shr 8) and 0xFF).toDouble(); val b = (value and 0xFF).toDouble()
    return (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
}
private fun c(dark: Long, light: Long): Color {
    val mode = HeliumPalette.theme
    if (mode == "win98" || mode == "anime" || mode == "clown") {
        val chosen = when (mode) {
            "win98" -> when (dark) {
                0xFF090B0E -> 0xFF008080; 0xFF12161C -> 0xFFC0C0C0; 0xFF1A2028 -> 0xFFDFDFDF
                0xFFF2F2F2 -> 0xFF000080; 0xFF89939F -> 0xFF404040; 0xFFF2F5F7 -> 0xFF000000; 0xFF111111 -> 0xFFFFFFFF
                else -> if (colorLuma(dark) < .16) 0xFFC0C0C0 else 0xFF707070
            }
            "anime" -> when (dark) {
                0xFF090B0E -> 0xFF21152D; 0xFF12161C -> 0xFF352342; 0xFF1A2028 -> 0xFF493255
                0xFFF2F2F2 -> 0xFFFF78B7; 0xFF89939F -> 0xFFB69CC1; 0xFFF2F5F7 -> 0xFFFFF1F8; 0xFF111111 -> 0xFF21152D
                else -> 0xFF5C426A
            }
            else -> when (dark) {
                0xFF090B0E -> 0xFF211018; 0xFF12161C -> 0xFF3A1825; 0xFF1A2028 -> 0xFF4A2630
                0xFFF2F2F2 -> 0xFFFF3030; 0xFF89939F -> 0xFFE8CF55; 0xFFF2F5F7 -> 0xFFFFFF5A; 0xFF111111 -> 0xFF211018
                else -> 0xFF7C2538
            }
        }
        return Color(chosen)
    }
    if (HeliumPalette.dark && mode == "dark") {
        val neumorphic = when (dark) {
            0xFF090B0E -> 0xFF1B2029
            0xFF12161C -> 0xFF222833
            0xFF1A2028 -> 0xFF171C24
            0xFFF2F2F2 -> 0xFFFF754F
            0xFF89939F -> 0xFF929BA8
            0xFFF2F5F7 -> 0xFFE9EDF3
            0xFF111111 -> 0xFF1B2029
            0xFF151515 -> 0xFF222833
            0xFFE9E9E9 -> 0xFFFF754F
            0xFF3A3A3A -> 0xFF303946
            0xFFFFFFFF -> 0xFFFFA184
            0xFF8A8A8A -> 0xFF9AA4B1
            0xFF101010 -> 0xFF171B22
            else -> dark
        }
        return Color(neumorphic)
    }
    return Color(if (HeliumPalette.dark) dark else light)
}
private val Bg: Color get() = c(0xFF090B0E, 0xFFF2F4F7)
private val Surface: Color get() = c(0xFF12161C, 0xFFFFFFFF)
private val Surface2: Color get() = c(0xFF1A2028, 0xFFE8EBEF)
private val Accent: Color get() = c(0xFFF2F2F2, 0xFF15191F)
private val Muted: Color get() = c(0xFF89939F, 0xFF66707C)
private val White: Color get() = c(0xFFF2F5F7, 0xFF12161C)
private val OnAccent: Color get() = c(0xFF111111, 0xFFFFFFFF)
// Big power button: dark when the VPN is off, clearly lighter when it is on.
private val PowerOff: Color get() = c(0xFF151515, 0xFF2B3038)
private val PowerOn: Color get() = c(0xFFE9E9E9, 0xFF9AA4B0)
private val PowerOffBorder: Color get() = c(0xFF3A3A3A, 0xFF1A1E24)
private val PowerOnBorder: Color get() = c(0xFFFFFFFF, 0xFFCDD3DA)
private val PowerOffText: Color get() = c(0xFF8A8A8A, 0xFFC5CBD3)
private val PowerOnText: Color get() = c(0xFF101010, 0xFFFFFFFF)

// Windows 98 uses square geometry across the whole Compose UI, not just cards.
private fun RoundedCornerShape(size: Dp): Shape =
    if (HeliumPalette.theme == "win98") androidx.compose.ui.graphics.RectangleShape else ComposeRoundedCornerShape(size)
private fun RoundedCornerShape(percent: Int): Shape =
    if (HeliumPalette.theme == "win98") androidx.compose.ui.graphics.RectangleShape else ComposeRoundedCornerShape(percent)

/** Soft neumorphic surface: layered tonal gradient and restrained raised shadow; no backdrop blur. */
private fun Modifier.liquidGlass(shape: Shape): Modifier {
    if (HeliumPalette.theme == "win98") {
        return this.background(Color(0xFFC0C0C0), androidx.compose.ui.graphics.RectangleShape)
            .border(2.dp, Color(0xFFFFFFFF), androidx.compose.ui.graphics.RectangleShape)
            .border(3.dp, Color(0xFF404040), androidx.compose.ui.graphics.RectangleShape)
    }
    if (HeliumPalette.dark && HeliumPalette.theme == "dark") {
        return this
            .shadow(13.dp, shape, clip = false, ambientColor = Color(0x99080A0F), spotColor = Color(0xCC080A0F))
            .background(
                Brush.linearGradient(listOf(Color(0xFF29313D), Color(0xFF202630), Color(0xFF1D232D))),
                shape
            )
            .border(1.dp, Color.White.copy(alpha = 0.055f), shape)
    }
    return this.background(c(0xE51A1E24, 0xF0E7EAEE), shape)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val storePrefs = getSharedPreferences("helium_store", MODE_PRIVATE)
        setContent {
            var themeMode by remember { mutableStateOf(storePrefs.getString("theme_mode", "dark") ?: "dark") }
            val systemDark = isSystemInDarkTheme()
            val dark = when (themeMode) { "light" -> false; "system" -> systemDark; else -> true }
            SideEffect {
                val transparent = android.graphics.Color.TRANSPARENT
                val bars = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            HeliumTheme(themeMode, dark) {
                HeliumApp(this, themeMode) { mode ->
                    themeMode = mode
                    storePrefs.edit().putString("theme_mode", mode).apply()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("open_profiles", false)) {
            sendBroadcast(Intent(ACTION_OPEN_PROFILES).setPackage(packageName))
        }
        if (intent.getBooleanExtra("open_updates", false)) {
            sendBroadcast(Intent(ACTION_OPEN_SETTINGS).setPackage(packageName))
        }
    }

    companion object {
        const val ACTION_OPEN_PROFILES = "cloud.terrum.helium.action.OPEN_PROFILES"
        const val ACTION_OPEN_SETTINGS = "cloud.terrum.helium.action.OPEN_SETTINGS"
    }
}

data class Profile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val address: String,
    val protocol: String,
    val raw: String,
    val sourceId: String? = null,
    val isSubscription: Boolean = false,
    val engineConfig: String? = null
)

data class Subscription(
    val id: String,
    val name: String,
    val url: String,
    val updatedAt: Long = 0L,
    val uploadBytes: Long? = null,
    val downloadBytes: Long? = null,
    val totalBytes: Long? = null,
    val expireAt: Long? = null,
    val webPageUrl: String? = null,
    val supportUrl: String? = null,
    val bannerUrl: String? = null,
    val announcement: String? = null,
    val profileTitle: String? = null,
    val updateInterval: Long? = null,
    val botUrl: String? = null,
    val contactEmail: String? = null
)

data class SubscriptionResponse(
    val body: String,
    val uploadBytes: Long?,
    val downloadBytes: Long?,
    val totalBytes: Long?,
    val expireAt: Long?,
    val webPageUrl: String?,
    val supportUrl: String?,
    val bannerUrl: String? = null,
    val announcement: String? = null,
    val profileTitle: String? = null,
    val updateInterval: Long? = null,
    val botUrl: String? = null,
    val contactEmail: String? = null
) {
    fun metadata(id: String, name: String, url: String, updatedAt: Long = System.currentTimeMillis()) =
        Subscription(id, name, url, updatedAt, uploadBytes, downloadBytes, totalBytes, expireAt, webPageUrl, supportUrl, bannerUrl, announcement, profileTitle, updateInterval, botUrl, contactEmail)
}

private class ProfileStore(context: Context) {
    private val prefs = context.getSharedPreferences("helium_store", Context.MODE_PRIVATE)
    fun loadProfiles(): List<Profile> = runCatching {
        val array = org.json.JSONArray(prefs.getString("profiles", "[]"))
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            Profile(o.getString("id"), o.getString("name"), o.getString("address"),
                o.getString("protocol"), o.getString("raw"),
                o.optString("sourceId").ifBlank { null }, o.optBoolean("isSubscription"),
                o.optString("engineConfig").takeIf { it.isNotBlank() })
        }
    }.getOrDefault(emptyList())
    fun saveSelectedProfileId(id: String?) {
        prefs.edit().putString("selected_profile_id", id).apply()
    }
    fun loadSelectedProfileId(): String? = prefs.getString("selected_profile_id", null)
    fun saveProfiles(items: List<Profile>) {
        val array = org.json.JSONArray()
        items.forEach { p ->
            array.put(org.json.JSONObject().put("id", p.id).put("name", p.name)
                .put("address", p.address).put("protocol", p.protocol).put("raw", p.raw)
                .put("sourceId", p.sourceId ?: "").put("isSubscription", p.isSubscription)
                .put("engineConfig", p.engineConfig ?: ""))
        }
        prefs.edit().putString("profiles", array.toString()).apply()
    }
    fun loadSubscriptions(): List<Subscription> = runCatching {
        val a = org.json.JSONArray(prefs.getString("subscriptions", "[]"))
        (0 until a.length()).map { i -> val o=a.getJSONObject(i)
            Subscription(
                o.getString("id"), o.getString("name"), o.getString("url"), o.optLong("updatedAt"),
                o.optLong("uploadBytes").takeIf { o.has("uploadBytes") && !o.isNull("uploadBytes") },
                o.optLong("downloadBytes").takeIf { o.has("downloadBytes") && !o.isNull("downloadBytes") },
                o.optLong("totalBytes").takeIf { o.has("totalBytes") && !o.isNull("totalBytes") },
                o.optLong("expireAt").takeIf { o.has("expireAt") && !o.isNull("expireAt") },
                o.optString("webPageUrl").takeIf { it.isNotBlank() },
                o.optString("supportUrl").takeIf { it.isNotBlank() },
                o.optString("bannerUrl").takeIf { it.isNotBlank() },
                o.optString("announcement").takeIf { it.isNotBlank() },
                o.optString("profileTitle").takeIf { it.isNotBlank() },
                o.optLong("updateInterval").takeIf { o.has("updateInterval") && !o.isNull("updateInterval") },
                o.optString("botUrl").takeIf { it.isNotBlank() },
                o.optString("contactEmail").takeIf { it.isNotBlank() }
            ) }
    }.getOrDefault(emptyList())
    fun saveSubscriptions(items: List<Subscription>) {
        val a=org.json.JSONArray()
        items.forEach { sub -> a.put(org.json.JSONObject().put("id", sub.id).put("name", sub.name)
            .put("url", sub.url).put("updatedAt", sub.updatedAt)
            .put("uploadBytes", sub.uploadBytes).put("downloadBytes", sub.downloadBytes)
            .put("totalBytes", sub.totalBytes).put("expireAt", sub.expireAt)
            .put("webPageUrl", sub.webPageUrl ?: "").put("supportUrl", sub.supportUrl ?: "")
            .put("bannerUrl", sub.bannerUrl ?: "").put("announcement", sub.announcement ?: "")
            .put("profileTitle", sub.profileTitle ?: "").put("updateInterval", sub.updateInterval)
            .put("botUrl", sub.botUrl ?: "").put("contactEmail", sub.contactEmail ?: "")) }
        prefs.edit().putString("subscriptions",a.toString()).apply()
    }
}

@Composable
private fun HeliumTheme(theme: String, dark: Boolean, content: @Composable () -> Unit) {
    SideEffect { HeliumPalette.dark = dark; HeliumPalette.theme = theme }
    val scheme = if (dark) darkColorScheme(
        primary = Accent, onPrimary = OnAccent, secondary = Accent,
        background = Bg, onBackground = White, surface = Surface, onSurface = White,
        surfaceVariant = Surface2, onSurfaceVariant = Muted
    ) else lightColorScheme(
        primary = Accent, onPrimary = OnAccent, secondary = Accent,
        background = Bg, onBackground = White, surface = Surface, onSurface = White,
        surfaceVariant = Surface2, onSurfaceVariant = Muted
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun HeliumApp(context: Context, themeMode: String, onThemeModeChange: (String) -> Unit) {
    val store = remember { ProfileStore(context) }
    var profiles by remember {
        mutableStateOf(store.loadProfiles().map { profile ->
            val remarks = (profile.engineConfig ?: profile.raw).let(::remarksFromXrayConfig)
            if (!remarks.isNullOrBlank() && profile.name != remarks) profile.copy(name = remarks) else profile
        }.also(store::saveProfiles))
    }
    var subscriptions by remember { mutableStateOf(store.loadSubscriptions()) }
    var selectedTab by remember { mutableStateOf(0) }
    val pagerState = rememberPagerState(pageCount = { 3 })
    // Tab taps / programmatic switches -> pager. A finished swipe -> selectedTab.
    LaunchedEffect(selectedTab) { if (pagerState.targetPage != selectedTab) pagerState.animateScrollToPage(selectedTab) }
    LaunchedEffect(pagerState) { snapshotFlow { pagerState.settledPage }.drop(1).collect { selectedTab = it } }
    var proMode by remember { mutableStateOf(context.getSharedPreferences("helium_store", Context.MODE_PRIVATE).getBoolean("pro_mode", false)) }
    var selectedProfile by remember {
        mutableStateOf(store.loadSelectedProfileId()?.takeIf { saved -> profiles.any { it.id == saved } }
            ?: profiles.firstOrNull()?.id)
    }
    var showImport by remember { mutableStateOf(false) }
    var showSubscription by remember { mutableStateOf(false) }
    var subscriptionPrefill by remember { mutableStateOf("") }
    var subscriptionLoading by remember { mutableStateOf(false) }
    var subscriptionError by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf("Импортируйте конфигурацию или добавьте подписку") }
    val scope = rememberCoroutineScope()
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("helium_store", Context.MODE_PRIVATE)
        while (true) {
            runCatching {
                val check = AppUpdater.check(context)
                val release = check.release
                if (check.isUpdateAvailable && release != null) {
                    val lastTag = prefs.getString("last_update_notice_tag", null)
                    if (lastTag != release.tagName) {
                        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        if (Build.VERSION.SDK_INT >= 26) {
                            manager.createNotificationChannel(NotificationChannel("helium_updates", "Обновления Helium", NotificationManager.IMPORTANCE_DEFAULT))
                        }
                        val open = PendingIntent.getActivity(context, 1903, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("open_updates", true), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                        val notification = NotificationCompat.Builder(context, "helium_updates")
                            .setSmallIcon(R.drawable.ic_stat_helium)
                            .setContentTitle("Доступно обновление Helium")
                            .setContentText("${release.tagName} · нажмите, чтобы открыть раздел обновлений")
                            .setStyle(NotificationCompat.BigTextStyle().bigText("Вышла новая версия ${release.tagName}. Откройте Helium → Настройки → Обновления."))
                            .setContentIntent(open).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_DEFAULT).build()
                        if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                            manager.notify(1903, notification)
                            prefs.edit().putString("last_update_notice_tag", release.tagName).apply()
                        }
                    }
                }
            }
            kotlinx.coroutines.delay(10 * 60 * 1000L)
        }
    }
    LaunchedEffect(selectedProfile, profiles) {
        profiles.firstOrNull { it.id == selectedProfile }?.let { selected ->
            context.getSharedPreferences("helium_vpn", Context.MODE_PRIVATE).edit()
                .putString("selected_profile_id", selected.id)
                .putString("selected_profile_raw", selected.raw)
                .putString("selected_profile_engine", selected.engineConfig ?: "")
                .putString("selected_profile_name", selected.name).apply()
        }
    }
    var vpnState by remember { mutableStateOf(HeliumVpnService.currentState) }
    var vpnMessage by remember { mutableStateOf("") }
    var homePingText by remember { mutableStateOf("Пинг ещё не проверялся") }
    var homePingBusy by remember { mutableStateOf(false) }
    var pingAllBusy by remember { mutableStateOf(false) }
    var showPingTargetDialog by remember { mutableStateOf(false) }
    var pendingPingProfileId by remember { mutableStateOf<String?>(null) }
    var pendingPingAll by remember { mutableStateOf(false) }
    var pendingPingTarget by remember { mutableStateOf<String?>(null) }
    val pingEndpointPrefs = remember { context.getSharedPreferences("helium_vpn", Context.MODE_PRIVATE) }
    var pingEndpointLines by remember {
        mutableStateOf(pingEndpointPrefs.getString("ping_endpoints", "Telegram|https://telegram.org/\\nYouTube|https://www.youtube.com/generate_204\\nDiscord|https://discord.com/app\\nCloudflare|https://cp.cloudflare.com/") ?: "")
    }
    val pingEndpoints = remember(pingEndpointLines) {
        pingEndpointLines.lines().mapNotNull { line ->
            val parts = line.split("|", limit = 2)
            val label = parts.getOrNull(0)?.trim().orEmpty()
            val url = parts.getOrNull(1)?.trim().orEmpty()
            if (label.isNotBlank() && url.startsWith("https://", true)) label to url else null
        }
    }
    val pingResults = remember { mutableStateMapOf<String, XrayBridge.ProbeResult>() }
    var downloadBps by remember { mutableStateOf(0L) }
    var uploadBps by remember { mutableStateOf(0L) }
    val downloadHistory = remember { mutableStateListOf<Long>() }
    val uploadHistory = remember { mutableStateListOf<Long>() }
    val pingingIds = remember { mutableStateMapOf<String, Boolean>() }
    /** Probes run in a separate process, so they work with the VPN on and go around it. */
    suspend fun runPings(
        targets: List<Profile>, timeoutSeconds: Int,
        onEach: (Int, XrayBridge.ProbeResult) -> Unit = { _, _ -> },
        targetOverride: String? = null
    ): List<XrayBridge.ProbeResult> {
        val assetDir = withContext(Dispatchers.IO) { XrayGeoData.ensure(context).absolutePath }
        val pingPrefs = context.getSharedPreferences("helium_vpn", Context.MODE_PRIVATE)
        val pingSource = pingPrefs.getString("ping_source", "custom") ?: "custom"
        val selectedEngine = pingPrefs.getString("selected_profile_engine", null)
        val subscriptionTarget = if (pingSource == "subscription") runCatching {
            val cfg = org.json.JSONObject(selectedEngine ?: "{}")
            listOf("pingTarget", "pingUrl", "testUrl", "urlTest").firstNotNullOfOrNull { key ->
                cfg.optString(key).takeIf { it.startsWith("https://", true) }
            }
        }.getOrNull() else null
        return PingClient.test(
            context, targets, assetDir, timeoutSeconds, onEach,
            pingPrefs.getInt("ping_batch_size", 5),
            pingPrefs.getString("ping_type", "http") ?: "http",
            targetOverride ?: subscriptionTarget ?: (pingPrefs.getString("ping_target", "https://cp.cloudflare.com/") ?: "https://cp.cloudflare.com/"),
            pingPrefs.getString("ping_http_method", "HEAD") ?: "HEAD"
        )
    }
    var profileSort by remember { mutableStateOf("latency") }
    var presets by remember { mutableStateOf(ConnectionPresetStore.load(context)) }
    var activePresetName by remember { mutableStateOf(context.getSharedPreferences("helium_store", Context.MODE_PRIVATE).getString("active_preset_name", null)) }
    var publicIp by remember { mutableStateOf("—") }
    LaunchedEffect(proMode, vpnState) {
        if (!proMode) { publicIp = "—"; return@LaunchedEffect }
        while (true) {
            val prefs = context.getSharedPreferences("helium_vpn", Context.MODE_PRIVATE)
            val endpoint = prefs.getString("public_ip_service", "https://api.ipify.org")?.trim().orEmpty()
            val jsonPath = prefs.getString("public_ip_json_path", "ip")?.trim().orEmpty()
            publicIp = withContext(Dispatchers.IO) {
                runCatching {
                    require(endpoint.startsWith("https://")) { "Используйте HTTPS-сервис" }
                    val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
                    val active = connectivity.activeNetwork
                    val vpnNetwork = (listOfNotNull(active) + connectivity.allNetworks.toList()).distinct().firstOrNull { network ->
                        connectivity.getNetworkCapabilities(network)?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) == true
                    }
                    // Helium itself is excluded from the VPN for control traffic. Explicitly bind IP lookup
                    // to the VPN network when present; otherwise use the ordinary active network.
                    val connection = ((vpnNetwork?.openConnection(URL(endpoint)) ?: URL(endpoint).openConnection()) as HttpURLConnection).apply {
                        connectTimeout = 7000; readTimeout = 7000
                        setRequestProperty("Accept", "application/json,text/plain,*/*")
                        setRequestProperty("Cache-Control", "no-cache")
                    }
                    try {
                        require(connection.responseCode in 200..299)
                        val body = connection.inputStream.bufferedReader().use { it.readText().take(4096) }.trim()
                        val parsed = runCatching {
                            var node: Any? = org.json.JSONObject(body)
                            jsonPath.split('.').filter { it.isNotBlank() }.forEach { key ->
                                node = when (node) {
                                    is org.json.JSONObject -> (node as org.json.JSONObject).opt(key)
                                    is org.json.JSONArray -> (node as org.json.JSONArray).opt(key.toIntOrNull() ?: -1)
                                    else -> null
                                }
                            }
                            when (node) {
                                is String -> node as String
                                is Number -> node.toString()
                                else -> ""
                            }
                        }.getOrNull().orEmpty()
                        val value = parsed.ifBlank { body.trim('"', '\'', ' ', '\n', '\r') }
                        require(value.matches(Regex("[0-9a-fA-F:.]{3,64}"))) { "Сервис вернул неожиданный ответ" }
                        value
                    } finally { connection.disconnect() }
                }.getOrElse { "Недоступен" }
            }
            kotlinx.coroutines.delay(60_000L)
        }
    }
    var deleteSubscriptionTarget by remember { mutableStateOf<Subscription?>(null) }
    val selectedForConnect = profiles.firstOrNull { it.id == selectedProfile }
    var pendingConnectProfileId by remember { mutableStateOf<String?>(null) }
    val vpnPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val p = profiles.firstOrNull { it.id == pendingConnectProfileId } ?: selectedForConnect
            if (p != null) {
                vpnState = "CONNECTING"
                val intent = Intent(context, HeliumVpnService::class.java).apply {
                    action = HeliumVpnService.ACTION_START
                    putExtra(HeliumVpnService.EXTRA_RAW, p.raw)
                    putExtra(HeliumVpnService.EXTRA_ENGINE_CONFIG, p.engineConfig)
                    putExtra(HeliumVpnService.EXTRA_NAME, p.name)
                }
                ContextCompat.startForegroundService(context, intent)
            }
        } else {
            vpnState = "DISCONNECTED"
            vpnMessage = "Разрешение VPN не предоставлено"
        }
    }
    DisposableEffect(context) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == MainActivity.ACTION_OPEN_PROFILES) {
                    selectedTab = 1
                } else if (intent?.action == MainActivity.ACTION_OPEN_SETTINGS) {
                    selectedTab = 2
                } else {
                    vpnState = intent?.getStringExtra(HeliumVpnService.EXTRA_STATE) ?: vpnState
                    vpnMessage = intent?.getStringExtra(HeliumVpnService.EXTRA_MESSAGE).orEmpty()
                    if (intent?.hasExtra(HeliumVpnService.EXTRA_DOWNLOAD_BPS) == true) {
                        downloadBps = intent.getLongExtra(HeliumVpnService.EXTRA_DOWNLOAD_BPS, 0L)
                        uploadBps = intent.getLongExtra(HeliumVpnService.EXTRA_UPLOAD_BPS, 0L)
                        downloadHistory.add(downloadBps); uploadHistory.add(uploadBps)
                        while (downloadHistory.size > 1800) downloadHistory.removeAt(0)
                        while (uploadHistory.size > 1800) uploadHistory.removeAt(0)
                    }
                    intent?.getStringExtra(HeliumVpnService.EXTRA_PROFILE_ID)?.takeIf { it.isNotBlank() }?.let { id ->
                        selectedProfile = id
                        store.saveSelectedProfileId(id)
                    }
                }
            }
        }
        val filter = android.content.IntentFilter().apply {
            addAction(HeliumVpnService.ACTION_STATE)
            addAction(MainActivity.ACTION_OPEN_PROFILES)
            addAction(MainActivity.ACTION_OPEN_SETTINGS)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    fun requestVpnConnection(profileOverride: Profile? = null) {
        val p = profileOverride ?: selectedForConnect
        if (p == null) { notice = "Сначала выберите сервер"; selectedTab = 1; return }
        context.getSharedPreferences("helium_vpn", Context.MODE_PRIVATE).edit()
            .putString("selected_profile_id", p.id)
            .putString("selected_profile_raw", p.raw)
            .putString("selected_profile_engine", p.engineConfig ?: "")
            .putString("selected_profile_name", p.name).apply()
        pendingConnectProfileId = p.id
        val prepare = VpnService.prepare(context)
        if (prepare != null) vpnPermissionLauncher.launch(prepare) else {
            vpnState = "CONNECTING"
            val intent = Intent(context, HeliumVpnService::class.java).apply {
                action = HeliumVpnService.ACTION_START
                putExtra(HeliumVpnService.EXTRA_RAW, p.raw)
                putExtra(HeliumVpnService.EXTRA_ENGINE_CONFIG, p.engineConfig)
                putExtra(HeliumVpnService.EXTRA_NAME, p.name)
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }
    LaunchedEffect(
        (context as? Activity)?.intent?.getBooleanExtra("tile_request_connect", false),
        (context as? Activity)?.intent?.getBooleanExtra("open_profiles", false),
        (context as? Activity)?.intent?.getBooleanExtra("open_updates", false)
    ) {
        val activity = context as? Activity
        if (activity?.intent?.getBooleanExtra("open_profiles", false) == true) {
            activity.intent.removeExtra("open_profiles")
            selectedTab = 1
        }
        if (activity?.intent?.getBooleanExtra("open_updates", false) == true) {
            activity.intent.removeExtra("open_updates")
            selectedTab = 2
        }
        if (activity?.intent?.getBooleanExtra("tile_request_connect", false) == true) {
            activity.intent.removeExtra("tile_request_connect")
            requestVpnConnection()
        }
    }

    fun stopVpnConnection() {
        context.startService(Intent(context, HeliumVpnService::class.java).setAction(HeliumVpnService.ACTION_STOP))
        vpnState = "DISCONNECTING"
    }

    Box(Modifier.fillMaxSize()) {
    if (themeMode == "anime") {
        Image(
            painter = painterResource(R.drawable.theme_anime_background),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = 0.30f
        )
        Box(Modifier.fillMaxSize().background(Color(0xA51A1026)))
    }
    if (themeMode == "clown") {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val colors = listOf(Color(0xFFFF3030), Color(0xFFFFE34D), Color(0xFF31D6A4), Color(0xFF8A5CFF))
            for (i in 0 until 70) {
                val x = ((i * 73) % 997) / 997f * size.width
                val y = ((i * 137) % 991) / 991f * size.height
                drawCircle(colors[i % colors.size].copy(alpha = 0.10f), radius = if (i % 3 == 0) 4.dp.toPx() else 2.dp.toPx(), center = Offset(x, y))
            }
        }
    }
    if (showPingTargetDialog) {
        AlertDialog(
            onDismissRequest = { showPingTargetDialog = false },
            title = { Text("Выбрать цель пинга", color = White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    pingEndpoints.forEach { (label, url) ->
                        TextButton(
                            onClick = {
                                showPingTargetDialog = false
                                val all = pendingPingAll
                                pendingPingAll = false
                                val p = profiles.firstOrNull { it.id == (pendingPingProfileId ?: selectedProfile) }
                                pendingPingProfileId = null
                                if (!homePingBusy && all && profiles.isNotEmpty()) scope.launch {
                                    homePingBusy = true
                                    homePingText = "Проверяем ${profiles.size} серверов → $label…"
                                    try {
                                        val targets = profiles.toList()
                                        targets.forEach { pingingIds[it.id] = true }
                                        val results = runPings(targets, pingEndpointPrefs.getInt("ping_timeout_seconds", 5), { index, result -> pingResults[targets[index].id] = result }, url)
                                        homePingText = "$label: доступно ${results.count { it.success }} из ${results.size}"
                                    } catch (e: Exception) { homePingText = "Ошибка проверки: ${e.message ?: e.javaClass.simpleName}" }
                                    finally { profiles.forEach { pingingIds.remove(it.id) }; homePingBusy = false }
                                } else if (p == null) homePingText = "Сначала выберите сервер"
                                else if (!homePingBusy) scope.launch {
                                    homePingBusy = true
                                    homePingText = "Проверяем ${p.name} → $label…"
                                    try {
                                        val result = runPings(listOf(p), pingEndpointPrefs.getInt("ping_timeout_seconds", 5), targetOverride = url).first()
                                        homePingText = if (result.success) "$label: ${result.delayMs} мс" else "$label: нет ответа"
                                    } catch (e: Exception) { homePingText = "Ошибка проверки: ${e.message ?: e.javaClass.simpleName}" }
                                    finally { homePingBusy = false }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(label, color = White) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPingTargetDialog = false }) { Text("Закрыть", color = Accent) } },
            containerColor = c(0xFF20252D, 0xFFF0F1F4),
            titleContentColor = White,
            textContentColor = White
        )
    }

    Surface(Modifier.fillMaxSize(), color = if (themeMode == "anime") Color.Transparent else Bg) {
        Box(Modifier.fillMaxSize()) {
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
                when (page) {
                    0 -> HomeScreen(
                        profile = profiles.firstOrNull { it.id == selectedProfile },
                        count = profiles.size, subscriptionCount = subscriptions.size, subscriptions = subscriptions,
                        onChoose = { selectedTab = 1 },
                        onImport = { showImport = true },
                        onSubscribe = { showSubscription = true },
                        notice = if (vpnMessage.isNotBlank()) vpnMessage else notice,
                        connectionState = vpnState, onConnect = { requestVpnConnection() }, onDisconnect = { stopVpnConnection() },
                        pingText = homePingText, pingBusy = homePingBusy, proMode = proMode,
                        onProModeChange = { enabled -> proMode = enabled; context.getSharedPreferences("helium_store", Context.MODE_PRIVATE).edit().putBoolean("pro_mode", enabled).apply() },
                        downloadBps = downloadBps, uploadBps = uploadBps, downloadHistory = downloadHistory.toList(), uploadHistory = uploadHistory.toList(),
                        publicIp = publicIp, activePresetName = activePresetName,
                        onPing = {
                            val p = profiles.firstOrNull { it.id == selectedProfile }
                            if (p == null) homePingText = "Сначала выберите сервер"
                            else if (!homePingBusy) scope.launch {
                                homePingBusy = true; homePingText = "Проверяем ${p.name}…"
                                try {
                                    val result = runPings(listOf(p), context.getSharedPreferences("helium_vpn", Context.MODE_PRIVATE).getInt("ping_timeout_seconds", 5)).first()
                                    homePingText = if (result.success) "Пинг: ${result.delayMs} мс" else "Сервер недоступен: ${result.error ?: "нет ответа"}"
                                } catch (e: Exception) { homePingText = "Ошибка проверки: ${e.message ?: e.javaClass.simpleName}" }
                                finally { homePingBusy = false }
                            }
                        },
                        onPingTargetPicker = {
                            pendingPingProfileId = selectedProfile
                            pingEndpointLines = pingEndpointPrefs.getString("ping_endpoints", pingEndpointLines) ?: pingEndpointLines
                            showPingTargetDialog = true
                        },
                        onPingTargetSelected = { target ->
                            val p = profiles.firstOrNull { it.id == selectedProfile }
                            if (p != null && !homePingBusy) scope.launch {
                                homePingBusy = true
                                homePingText = "Проверяем ${p.name} → $target…"
                                try {
                                    val url = pingEndpoints.firstOrNull { it.first == target }?.second ?: target
                                    val result = runPings(listOf(p), context.getSharedPreferences("helium_vpn", Context.MODE_PRIVATE).getInt("ping_timeout_seconds", 5), targetOverride = url).first()
                                    homePingText = if (result.success) "$target: ${result.delayMs} мс" else "$target: нет ответа"
                                } catch (e: Exception) { homePingText = "Ошибка проверки: ${e.message ?: e.javaClass.simpleName}" }
                                finally { homePingBusy = false }
                            }
                        }
                    )
                    1 -> ProfilesScreen(profiles, subscriptions, selectedProfile, proMode,
                        presets = presets,
                        activePresetName = activePresetName,
                        onRunPreset = { preset ->
                            val candidates = profiles.filter { profile -> preset.matches(profile) }
                            if (candidates.isEmpty()) {
                                notice = "Для пресета «${preset.name}» нет подходящих серверов"
                                android.widget.Toast.makeText(context, notice, android.widget.Toast.LENGTH_LONG).show()
                            } else scope.launch {
                                android.widget.Toast.makeText(context, "Пресет «${preset.name}»: проверяю серверы…", android.widget.Toast.LENGTH_SHORT).show()
                                val prefs = context.getSharedPreferences("helium_vpn", Context.MODE_PRIVATE)
                                homePingText = "Пресет «${preset.name}»: запускаю проверку ${candidates.size} серверов…"
                                try {
                                    val chosen: Profile? = if (preset.strategy == "selected") {
                                        candidates.firstOrNull { it.id == selectedProfile }
                                    } else {
                                        val results = runPings(candidates, preset.timeoutSeconds, onEach = { index, result ->
                                            candidates.getOrNull(index)?.let { pingResults[it.id] = result }
                                        })
                                        val bestIndex = results.indices.filter { results[it].success && results[it].delayMs != null }
                                            .minByOrNull { results[it].delayMs!! }
                                        bestIndex?.let { candidates[it] }
                                    }
                                    if (chosen == null) {
                                        notice = "Пресет «${preset.name}»: нет успешных результатов пинга. Проверьте подключение и настройки пинга."
                                        android.widget.Toast.makeText(context, notice, android.widget.Toast.LENGTH_LONG).show()
                                        homePingText = notice
                                    } else {
                                        activePresetName = preset.name
                                        context.getSharedPreferences("helium_store", Context.MODE_PRIVATE).edit().putString("active_preset_name", preset.name).apply()
                                        selectedProfile = chosen.id; store.saveSelectedProfileId(chosen.id)
                                        prefs.edit().putBoolean("auto_fastest_enabled", preset.autoSwitch && preset.action == "connect")
                                            .putString("auto_fastest_protocol", preset.protocol)
                                            .putInt("auto_fastest_interval_minutes", preset.intervalMinutes)
                                            .putInt("auto_fastest_improvement_percent", preset.minImprovementPercent).apply()
                                        if (preset.action == "connect") requestVpnConnection(chosen)
                                        notice = if (preset.action == "connect") "Пресет «${preset.name}»: подключение к ${chosen.name}" else "Пресет «${preset.name}»: выбран ${chosen.name}"
                                        android.widget.Toast.makeText(context, notice, android.widget.Toast.LENGTH_LONG).show()
                                        homePingText = "${chosen.name} · ${pingResults[chosen.id]?.delayMs ?: "—"} мс"
                                    }
                                } catch (error: Throwable) {
                                    notice = "Пресет «${preset.name}»: ${error.message ?: "ошибка проверки"}"
                                    android.widget.Toast.makeText(context, notice, android.widget.Toast.LENGTH_LONG).show()
                                    homePingText = notice
                                }
                            }
                        },
                        pingResults = pingResults.toMap(), pingingIds = pingingIds, pingAllBusy = pingAllBusy, sortMode = profileSort,
                        onSortChange = { profileSort = it },
                        onPingAll = {
                            if (!pingAllBusy && profiles.isNotEmpty()) scope.launch {
                                pingAllBusy = true
                                profileSort = "latency"
                                val targets = profiles.toList()
                                targets.forEach { pingingIds[it.id] = true }
                                homePingText = "Проверяем ${targets.size} конфигураций…"
                                try {
                                    val results = runPings(targets, context.getSharedPreferences("helium_vpn", Context.MODE_PRIVATE).getInt("ping_timeout_seconds", 5), onEach = { index, result ->
                                        pingResults[targets[index].id] = result
                                        pingingIds.remove(targets[index].id)
                                    })
                                    val ok = results.count { it.success }
                                    val best = results.indices.filter { results[it].success && results[it].delayMs != null }
                                        .minByOrNull { results[it].delayMs!! }
                                    homePingText = if (best != null)
                                        "Проверено: $ok/${targets.size} · лучший ${targets[best].name}: ${results[best].delayMs} мс"
                                    else "Доступных серверов: 0 из ${targets.size}"
                                    profileSort = "latency"
                                } catch (e: Exception) {
                                    homePingText = "Ошибка проверки: ${e.message ?: e.javaClass.simpleName}"
                                } finally {
                                    targets.forEach { pingingIds.remove(it.id) }
                                    pingAllBusy = false
                                }
                            }
                        },
                        onPingAllLongPress = {
                            pendingPingAll = true
                            pendingPingProfileId = null
                            pingEndpointLines = pingEndpointPrefs.getString("ping_endpoints", pingEndpointLines) ?: pingEndpointLines
                            showPingTargetDialog = true
                        },
                        onSelect = {
                            val chosen = profiles.firstOrNull { profile -> profile.id == it }
                            activePresetName = null
                            context.getSharedPreferences("helium_store", Context.MODE_PRIVATE).edit().remove("active_preset_name").apply()
                            selectedProfile = it
                            store.saveSelectedProfileId(it)
                            // Manual selection disables auto-fastest and restarts the live tunnel on the chosen profile.
                            context.getSharedPreferences("helium_vpn", Context.MODE_PRIVATE).edit()
                                .putBoolean("auto_fastest_enabled", false).apply()
                            if (vpnState == "CONNECTED" && chosen != null) requestVpnConnection(chosen)
                        },
                        onImport = { showImport = true },
                        onSubscribe = { showSubscription = true },
                        onDelete = { id ->
                            profiles = profiles.filterNot { it.id == id }; store.saveProfiles(profiles)
                            if (selectedProfile == id) {
                                selectedProfile = profiles.firstOrNull()?.id
                                store.saveSelectedProfileId(selectedProfile)
                            }
                        },
                        onPingProfileLongPress = { profile ->
                            pendingPingProfileId = profile.id
                            pingEndpointLines = pingEndpointPrefs.getString("ping_endpoints", pingEndpointLines) ?: pingEndpointLines
                            showPingTargetDialog = true
                        },
                        onPingProfile = { profile ->
                            if (pingingIds[profile.id] != true) scope.launch {
                                pingingIds[profile.id] = true
                                try {
                                    pingResults[profile.id] = runPings(listOf(profile), context.getSharedPreferences("helium_vpn", Context.MODE_PRIVATE).getInt("ping_timeout_seconds", 5)).first()
                                } catch (e: Exception) {
                                    pingResults[profile.id] = XrayBridge.ProbeResult(false, null, e.message ?: "Ошибка проверки")
                                } finally { pingingIds.remove(profile.id) }
                            }
                        },
                        onConnectProfile = { profile ->
                            activePresetName = null
                            context.getSharedPreferences("helium_store", Context.MODE_PRIVATE).edit().remove("active_preset_name").apply()
                            selectedProfile = profile.id
                            store.saveSelectedProfileId(profile.id)
                            context.getSharedPreferences("helium_vpn", Context.MODE_PRIVATE).edit().putBoolean("auto_fastest_enabled", false).apply()
                            requestVpnConnection(profile)
                        },
                        onTestSubscription = { sub ->
                            selectedTab = 0
                            if (!homePingBusy) scope.launch {
                                homePingBusy = true
                                homePingText = "Загружаем подписку ${sub.name} и проверяем серверы…"
                                try {
                                    val response = withContext(Dispatchers.IO) { downloadSubscription(sub.url) }
                                    val imported = parsePayload(response.body, sub.id, true)
                                    if (imported.isEmpty()) throw IllegalStateException(subscriptionFormatHint(sub.url, response.body))
                                    val results = runPings(imported, context.getSharedPreferences("helium_vpn", Context.MODE_PRIVATE).getInt("ping_timeout_seconds", 5))
                                    val passed = results.count { it.success }
                                    val bestIndex = results.indices.filter { results[it].success && results[it].delayMs != null }
                                        .minByOrNull { results[it].delayMs!! }
                                    val best = bestIndex?.let { " · быстрее всех: ${imported[it].name}, ${results[it].delayMs} мс" }.orEmpty()
                                    val usage = response.totalBytes?.let { total ->
                                        val used = (response.uploadBytes ?: 0L) + (response.downloadBytes ?: 0L)
                                        " · трафик ${formatBytes(used)}/${formatBytes(total)}"
                                    }.orEmpty()
                                    val expiry = response.expireAt?.takeIf { it > 0L }?.let { " · до ${formatExpiry(it)}" }.orEmpty()
                                    homePingText = "${sub.name}: доступно $passed из ${results.size}$best$usage$expiry"
                                } catch (e: Exception) {
                                    homePingText = "Проверка подписки не пройдена: ${e.message ?: e.javaClass.simpleName}"
                                } finally { homePingBusy = false }
                            }
                        },
                        onRefresh = { sub ->
                            scope.launch {
                                notice = "Обновляем ${sub.name}…"
                                runCatching {
                                    val response = withContext(Dispatchers.IO) { downloadSubscription(sub.url) }
                                    val imported = parsePayload(response.body, sub.id, true)
                                    if (imported.isEmpty()) throw IllegalStateException(subscriptionFormatHint(sub.url, response.body))
                                    profiles = profiles.filterNot { it.sourceId == sub.id } + imported
                                    store.saveProfiles(profiles)
                                    subscriptions = subscriptions.map { existing ->
                                        if (existing.id == sub.id) response.metadata(sub.id, response.profileTitle?.takeIf { it.isNotBlank() } ?: sub.name, sub.url).copy(
                                            uploadBytes = response.uploadBytes ?: existing.uploadBytes,
                                            downloadBytes = response.downloadBytes ?: existing.downloadBytes,
                                            totalBytes = response.totalBytes ?: existing.totalBytes,
                                            expireAt = response.expireAt ?: existing.expireAt,
                                            webPageUrl = response.webPageUrl ?: existing.webPageUrl,
                                            supportUrl = response.supportUrl ?: existing.supportUrl,
                                            bannerUrl = response.bannerUrl ?: existing.bannerUrl,
                                            announcement = response.announcement ?: existing.announcement,
                                            profileTitle = response.profileTitle ?: existing.profileTitle,
                                            updateInterval = response.updateInterval ?: existing.updateInterval,
                                            botUrl = response.botUrl ?: existing.botUrl,
                                            contactEmail = response.contactEmail ?: existing.contactEmail
                                        ) else existing
                                    }
                                    store.saveSubscriptions(subscriptions)
                                    notice = "Обновлено: ${imported.size} конфигураций"
                                }.onFailure { notice = "Не удалось обновить подписку: ${it.message}" }
                            }
                        },
                        onDeleteSubscription = { sub ->
                            subscriptions = subscriptions.filterNot { it.id == sub.id }; store.saveSubscriptions(subscriptions)
                            profiles = profiles.filterNot { it.sourceId == sub.id }; store.saveProfiles(profiles)
                        }
                    )
                    else -> SettingsScreen(
                        proMode = proMode,
                        onProModeChange = { enabled -> proMode = enabled; context.getSharedPreferences("helium_store", Context.MODE_PRIVATE).edit().putBoolean("pro_mode", enabled).apply() },
                        subscriptionCount = subscriptions.size,
                        themeMode = themeMode, onThemeModeChange = onThemeModeChange, connectionState = vpnState,
                        presets = presets,
                        onSavePresets = { updated -> presets = updated; ConnectionPresetStore.save(context, updated) }
                    )
                }
                }
            BoxWithConstraints(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp).height(68.dp)
                    .liquidGlass(RoundedCornerShape(percent = 50)).clip(RoundedCornerShape(percent = 50))
            ) {
                val tabWidth = maxWidth / 3
                // Follow the pager's live drag offset 1:1 instead of animating only after settling.
                val indicatorX = tabWidth * (pagerState.currentPage + pagerState.currentPageOffsetFraction) + 4.dp
                val haptics = LocalHapticFeedback.current
                Box(Modifier.offset(x = indicatorX).padding(vertical = 4.dp).width(tabWidth - 8.dp).fillMaxHeight()
                    .background(c(0xFF454C56, 0xFFB8C0CA), RoundedCornerShape(percent = 50)))
                Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf("Главная", "Профили", "Настройки").forEachIndexed { index, label ->
                        val active = pagerState.currentPage == index
                        Column(
                            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(percent = 50))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedTab = index
                                }.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                        ) {
                            Text(listOf("⌂", "▤", "⚙")[index], color = if (active) White else Muted, fontSize = 19.sp)
                            Text(label, color = if (active) White else Muted, fontSize = 9.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }
            }
        }
    }
    }

    if (showImport) {
        ImportDialog(onDismiss = { showImport = false }, onImport = { input ->
            val value = input.trim()
            if (value.startsWith("http://", true) || value.startsWith("https://", true)) {
                subscriptionPrefill = value
                showImport = false
                showSubscription = true
            } else {
                val parsed = parsePayload(value, null, false)
                if (parsed.isNotEmpty()) {
                    profiles = profiles + parsed
                    store.saveProfiles(profiles)
                    selectedProfile = parsed.first().id
                    store.saveSelectedProfileId(selectedProfile)
                    notice = "Добавлено конфигураций: ${parsed.size}"
                    showImport = false
                } else notice = "Не удалось распознать конфигурацию. Проверьте ссылку или формат."
            }
        })
    }
    if (showSubscription) {
        SubscriptionDialog(
            loading = subscriptionLoading,
            error = subscriptionError,
            initialUrl = subscriptionPrefill,
            onDismiss = { if (!subscriptionLoading) { showSubscription = false; subscriptionError = null; subscriptionPrefill = "" } },
            onAdd = { name, url ->
                if (!subscriptionLoading) scope.launch {
                    subscriptionLoading = true
                    subscriptionError = null
                    notice = "Загружаем подписку…"
                    try {
                        val response = withContext(Dispatchers.IO) { downloadSubscription(url) }
                        val id = UUID.randomUUID().toString()
                        val imported = parsePayload(response.body, id, true)
                        if (imported.isEmpty()) throw IllegalArgumentException(subscriptionFormatHint(url, response.body))
                        val resolvedName = response.profileTitle?.takeIf { it.isNotBlank() } ?: name.takeIf { it.isNotBlank() } ?: URL(url).host
                        val sub = response.metadata(id, resolvedName, url)
                        subscriptions = subscriptions + sub
                        store.saveSubscriptions(subscriptions)
                        profiles = profiles + imported
                        store.saveProfiles(profiles)
                        if (selectedProfile == null) {
                            selectedProfile = imported.firstOrNull()?.id
                            store.saveSelectedProfileId(selectedProfile)
                        }
                        notice = "Подписка добавлена: ${imported.size} серверов"
                        showSubscription = false
                        subscriptionPrefill = ""
                    } catch (e: Exception) {
                        val message = e.message ?: "Неизвестная ошибка"
                        subscriptionError = message
                        notice = "Ошибка подписки: $message"
                    } finally {
                        subscriptionLoading = false
                    }
                }
            }
        )
    }
}

@Composable
private fun PowerGlyph(color: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(42.dp)) {
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        val cx = size.width / 2f
        val cy = size.height / 2f
        drawArc(color, 42f, 276f, false,
            androidx.compose.ui.geometry.Offset(5.dp.toPx(), 5.dp.toPx()),
            androidx.compose.ui.geometry.Size(size.width - 10.dp.toPx(), size.height - 10.dp.toPx()), style = stroke)
        drawLine(color, androidx.compose.ui.geometry.Offset(cx, 1.dp.toPx()),
            androidx.compose.ui.geometry.Offset(cx, size.height * .48f), strokeWidth = 3.2.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round)
    }
}

@Composable
fun HomeScreen(
    profile: Profile?, count: Int, subscriptionCount: Int, subscriptions: List<Subscription>,
    onChoose: () -> Unit, onImport: () -> Unit, onSubscribe: () -> Unit, notice: String,
    connectionState: String, onConnect: () -> Unit, onDisconnect: () -> Unit,
    pingText: String, pingBusy: Boolean, proMode: Boolean,
    downloadBps: Long, uploadBps: Long, downloadHistory: List<Long>, uploadHistory: List<Long>,
    publicIp: String = "—", activePresetName: String? = null, onPing: () -> Unit, onPingTargetPicker: () -> Unit = {}, onPingTargetSelected: (String) -> Unit = {}, onProModeChange: (Boolean) -> Unit = {}
) {
    var chartRange by remember { mutableStateOf("5м") }
    val chartPoints = when (chartRange) { "15м" -> 450; "30м" -> 900; "1ч" -> 1800; else -> 150 }
    val connected = connectionState == "CONNECTED"
    val busy = connectionState == "CONNECTING" || connectionState == "DISCONNECTING"
    val action = if (connected) onDisconnect else onConnect
    val statusText = when (connectionState) {
        "CONNECTED" -> "Подключено"
        "CONNECTING" -> "Подключаемся…"
        "DISCONNECTING" -> "Отключаемся…"
        "PAUSED" -> "На паузе"
        "ERROR" -> "Не удалось подключиться"
        else -> "Нажмите, чтобы подключиться"
    }
    val statusColor = if (connected) Accent else if (connectionState == "ERROR") c(0xFFB8B8B8, 0xFF5C646E) else Muted
    val powerFill by animateColorAsState(if (connected) PowerOn else PowerOff, tween(400), label = "powerFill")
    val powerBorder by animateColorAsState(if (connected) PowerOnBorder else PowerOffBorder, tween(400), label = "powerBorder")
    val powerText by animateColorAsState(if (connected) PowerOnText else PowerOffText, tween(400), label = "powerText")

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 104.dp, start = 20.dp, end = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("²", color = White, fontSize = 8.sp, lineHeight = 8.sp, modifier = Modifier.align(Alignment.Start))
                        Text("He", color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp)
                    }
                }
                Text("HELIUM", fontSize = 20.sp, fontWeight = FontWeight.Light, letterSpacing = 4.sp, color = White)
            }
            Row(Modifier.padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(false to "MIN", true to "PRO").forEach { (isPro, label) ->
                    Box(Modifier.clip(RoundedCornerShape(percent = 50)).clickable { onProModeChange(isPro) }.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(label, color = if (proMode == isPro) White else Muted, fontSize = 10.sp, fontWeight = if (proMode == isPro) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))

        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val orbitTransition = rememberInfiniteTransition(label = "heliumElectrons")
            val orbitAngle by orbitTransition.animateFloat(
                initialValue = 0f, targetValue = 360f,
                animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Restart),
                label = "electronOrbit"
            )
            val powerScale by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (busy) 0.965f else 1f,
                animationSpec = tween(420, easing = FastOutSlowInEasing),
                label = "powerScale"
            )
            val breathe by rememberInfiniteTransition(label = "powerBreathing").animateFloat(
                initialValue = 0.985f, targetValue = 1.015f,
                animationSpec = infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "powerBreathe"
            )
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(188.dp)) {
                if (connected || busy) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        drawCircle(
                            color = Accent.copy(alpha = if (connected) .13f else .07f),
                            radius = size.minDimension * .47f,
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                        val rx = size.width * .42f
                        val ry = size.height * .17f
                        listOf(0f, 60f, 120f).forEach { tilt ->
                            rotate(tilt, center) {
                                drawOval(
                                    color = Accent.copy(alpha = .42f),
                                    topLeft = Offset(center.x - rx, center.y - ry),
                                    size = Size(rx * 2f, ry * 2f),
                                    style = Stroke(width = 1.dp.toPx())
                                )
                                val radians = (orbitAngle + tilt * 1.7f) * (PI / 180.0)
                                drawCircle(
                                    color = Accent,
                                    radius = 3.2.dp.toPx(),
                                    center = Offset(
                                        center.x + cos(radians).toFloat() * rx,
                                        center.y + sin(radians).toFloat() * ry
                                    )
                                )
                            }
                        }
                    }
                }
                if (busy) CircularProgressIndicator(Modifier.size(142.dp), color = Muted, strokeWidth = 2.dp)
                Box(
                    Modifier.size(118.dp)
                        .graphicsLayer {
                            val scale = powerScale * if (connected) breathe else 1f
                            scaleX = scale
                            scaleY = scale
                        }
                        .shadow(18.dp, CircleShape, clip = false, ambientColor = Color(0xAA080A0F), spotColor = Color(0xCC080A0F))
                        .background(
                            Brush.linearGradient(
                                if (connected) listOf(Color(0xFFFF946F), Color(0xFFE95F3E))
                                else listOf(Color(0xFF2A323F), Color(0xFF1B212B))
                            ), CircleShape
                        )
                        .border(1.dp, if (connected) Color(0xFFFFB49A).copy(alpha = .75f) else Color.White.copy(alpha = .08f), CircleShape)
                        .clip(CircleShape)
                        .clickable(enabled = !busy && profile != null, onClick = action),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("²", color = powerText.copy(alpha = .82f), fontSize = 14.sp, lineHeight = 14.sp, modifier = Modifier.align(Alignment.Start))
                        Text("He", color = powerText, fontSize = 37.sp, fontWeight = FontWeight.Bold, lineHeight = 40.sp, letterSpacing = (-2).sp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(8.dp).background(if (connected) Accent else statusColor, CircleShape))
                Text(statusText, color = if (connected) c(0xFFEAEAEA, 0xFF20252B) else White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                if (connected) {
                    Text("·", color = Muted, fontSize = 14.sp)
                    Text(
                        when {
                            pingBusy -> "Проверка…"
                            pingText.startsWith("Пинг:") -> "Пинг · ${pingText.removePrefix("Пинг:").trim()}"
                            else -> "Пинг"
                        },
                        color = Accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.combinedClickable(
                            enabled = !pingBusy,
                            onClick = onPing,
                            onLongClick = onPingTargetPicker
                        )
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth().liquidGlass(RoundedCornerShape(16.dp))
                    .clickable(onClick = onChoose).padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(profile?.let { leadingServerEmoji(it.name) ?: "◎" } ?: "◎", color = Accent, fontSize = 20.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("СЕРВЕР", color = Muted, fontSize = 8.sp, letterSpacing = 1.3.sp)
                    Text(profile?.let { displayServerName(it.name) } ?: "Выбрать сервер", color = White, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (profile != null) {
                        Text("${profile.protocol.uppercase()}  ·  ${profile.address}", color = Muted, fontSize = 10.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text("›", color = Muted, fontSize = 25.sp)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().liquidGlass(RoundedCornerShape(16.dp)).padding(horizontal = 15.dp, vertical = 13.dp),
                horizontalArrangement = Arrangement.SpaceEvenly) {
                Column(Modifier.weight(1f)) {
                    Text("↓ СКАЧИВАНИЕ", color = Muted, fontSize = 9.sp, letterSpacing = .6.sp)
                    Text(formatUiRate(downloadBps), color = White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
                Column(Modifier.weight(1f)) {
                    Text("↑ ОТПРАВКА", color = Muted, fontSize = 9.sp, letterSpacing = .6.sp)
                    Text(formatUiRate(uploadBps), color = White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (proMode) {
                Spacer(Modifier.height(9.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    listOf("5м", "15м", "30м", "1ч").forEach { range ->
                        TextButton(onClick = { chartRange = range }, contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp)) {
                            Text(range, color = if (chartRange == range) White else Muted, fontSize = 9.sp,
                                fontWeight = if (chartRange == range) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
                TrafficMiniChart(downloadHistory.takeLast(chartPoints), uploadHistory.takeLast(chartPoints), Modifier.fillMaxWidth().height(132.dp), chartRange)
            }
            if (proMode) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().liquidGlass(RoundedCornerShape(14.dp)).padding(horizontal = 13.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column { Text("ПУБЛИЧНЫЙ IP", color = Muted, fontSize = 9.sp); Text(publicIp, color = White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
            if (!activePresetName.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().liquidGlass(RoundedCornerShape(14.dp)).padding(horizontal = 13.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).background(Accent, CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("АКТИВНЫЙ ПРЕСЕТ", color = Muted, fontSize = 8.sp, letterSpacing = .8.sp)
                        Text(activePresetName.orEmpty(), color = White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("В ИСПОЛЬЗОВАНИИ", color = Accent, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (connectionState == "ERROR" && notice.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(notice, color = c(0xFFBDBDBD, 0xFF4F5762), fontSize = 10.sp, lineHeight = 14.sp,
                    modifier = Modifier.fillMaxWidth(), maxLines = 6, overflow = TextOverflow.Ellipsis)
            }

        }

        if (proMode) {
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f).liquidGlass(RoundedCornerShape(18.dp)).padding(15.dp)) {
                Text("СЕРВЕРЫ", color = Muted, fontSize = 9.sp, letterSpacing = 1.2.sp)
                Spacer(Modifier.height(5.dp)); Text(count.toString(), color = White, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
            }
            Column(Modifier.weight(1f).liquidGlass(RoundedCornerShape(18.dp)).padding(15.dp)) {
                Text("ПОДПИСКИ", color = Muted, fontSize = 9.sp, letterSpacing = 1.2.sp)
                Spacer(Modifier.height(5.dp)); Text(subscriptionCount.toString(), color = White, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        }
        subscriptions.firstOrNull()?.let { sub ->
            Spacer(Modifier.height(12.dp))
            Column(Modifier.fillMaxWidth().liquidGlass(RoundedCornerShape(18.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("ПОДПИСКА", color = Muted, fontSize = 9.sp, letterSpacing = 1.1.sp)
                        Text(sub.profileTitle?.takeIf { it.isNotBlank() } ?: sub.name, color = White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text("АКТИВНА", color = Muted, fontSize = 10.sp)
                }
                SubscriptionBanner(sub.bannerUrl.orEmpty(), "")
                sub.announcement?.takeIf { it.isNotBlank() }?.let { Text(it, color = White, fontSize = 11.sp, lineHeight = 15.sp, maxLines = 5, overflow = TextOverflow.Ellipsis) }
                val used = (sub.uploadBytes ?: 0L) + (sub.downloadBytes ?: 0L)
                if (sub.uploadBytes != null || sub.downloadBytes != null || sub.totalBytes != null) {
                    Text("Трафик  ${formatBytes(used)} / ${sub.totalBytes?.let(::formatBytes) ?: "∞"}", color = White, fontSize = 11.sp)
                    if (sub.totalBytes != null && sub.totalBytes > 0) {
                        val fraction = (used.toFloat() / sub.totalBytes.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth().height(5.dp), color = Accent, trackColor = Surface2)
                    }
                }
                sub.expireAt?.takeIf { it > 0L }?.let { Text("Действует до  ${formatExpiry(it)}", color = Muted, fontSize = 11.sp) }
                val context = LocalContext.current
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    sub.webPageUrl?.let { Text("Сайт", color = White, fontSize = 10.sp, modifier = Modifier.clickable { openExternalUrl(context, it) }) }
                    sub.supportUrl?.let { Text("Поддержка", color = White, fontSize = 10.sp, modifier = Modifier.clickable { openExternalUrl(context, it) }) }
                    sub.botUrl?.let { Text("Бот", color = White, fontSize = 10.sp, modifier = Modifier.clickable { openExternalUrl(context, it) }) }
                    sub.contactEmail?.let { Text("Email", color = White, fontSize = 10.sp, modifier = Modifier.clickable { openExternalUrl(context, if (it.startsWith("mailto:")) it else "mailto:$it") }) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        ActionCard("Добавить сервер или подписку", "＋", Modifier.fillMaxWidth(), onImport)
        if (connectionState != "ERROR" && notice.isNotBlank() && notice != "Импортируйте конфигурацию или добавьте подписку") {
            Spacer(Modifier.height(8.dp))
            Text(notice, color = Muted, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        }
    }

@Composable
private fun PingPulse() {
    val transition = rememberInfiniteTransition(label = "pingPulse")
    val scale by transition.animateFloat(initialValue = 0.72f, targetValue = 1.35f,
        animationSpec = infiniteRepeatable(tween(720), RepeatMode.Reverse), label = "pingScale")
    val alpha by transition.animateFloat(initialValue = 0.75f, targetValue = 0.18f,
        animationSpec = infiniteRepeatable(tween(720), RepeatMode.Reverse), label = "pingAlpha")
    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(12.dp).graphicsLayer(scaleX = scale, scaleY = scale)
            .border(1.dp, Accent.copy(alpha = alpha), CircleShape))
        Box(Modifier.size(5.dp).background(Accent, CircleShape))
    }
}

@Composable private fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.background(Surface, RoundedCornerShape(18.dp)).padding(16.dp)) {
        Text(title, color = Muted, fontSize = 9.sp, letterSpacing = 1.3.sp)
        Spacer(Modifier.height(7.dp)); Text(value, color = White, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
    }
}
@Composable private fun ActionCard(title: String, symbol: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(modifier.height(66.dp).background(Surface, RoundedCornerShape(16.dp)).clickable(onClick=onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(symbol, color = Accent, fontSize = 23.sp)
        Text(title, color = White, fontSize = 11.sp, fontWeight = FontWeight.Medium, lineHeight = 15.sp)
    }
}

@Composable
private fun FilterPill(title: String, value: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(13.dp))
            .border(1.dp, c(0xFF29323C, 0xFFD8DDE3), RoundedCornerShape(13.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(title.uppercase(), color = Muted, fontSize = 8.sp, letterSpacing = .8.sp)
        Text(value, color = if (value == "Все") White else Accent, fontSize = 11.sp,
            fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}


@Composable
private fun ProfilesScreen(
    profiles: List<Profile>, subscriptions: List<Subscription>, selected: String?, proMode: Boolean,
    presets: List<ConnectionPreset>, activePresetName: String? = null, onRunPreset: (ConnectionPreset) -> Unit,
    pingResults: Map<String, XrayBridge.ProbeResult>, pingingIds: Map<String, Boolean>, pingAllBusy: Boolean, sortMode: String,
    onSortChange: (String) -> Unit, onPingAll: () -> Unit, onPingAllLongPress: () -> Unit,
    onSelect: (String) -> Unit, onImport: () -> Unit, onSubscribe: () -> Unit,
    onDelete: (String) -> Unit, onPingProfile: (Profile) -> Unit, onPingProfileLongPress: (Profile) -> Unit, onConnectProfile: (Profile) -> Unit, onTestSubscription: (Subscription) -> Unit,
    onRefresh: (Subscription) -> Unit, onDeleteSubscription: (Subscription) -> Unit
) {
    var deleteTarget by remember { mutableStateOf<Profile?>(null) }
    var menuTarget by remember { mutableStateOf<Profile?>(null) }
    var configTarget by remember { mutableStateOf<Profile?>(null) }
    var qrTarget by remember { mutableStateOf<Profile?>(null) }
    val context = LocalContext.current
    var deleteSubTarget by remember { mutableStateOf<Subscription?>(null) }
    var subscriptionMenuTarget by remember { mutableStateOf<Subscription?>(null) }
    var expandedProfile by remember { mutableStateOf<String?>(null) }
    var expandedSubscription by remember { mutableStateOf<String?>(null) }
    var filtersExpanded by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var protocolFilter by remember { mutableStateOf("Все") }
    var transportFilter by remember { mutableStateOf("Все") }
    var availabilityFilter by remember { mutableStateOf("Все") }
    var showProtocolMenu by remember { mutableStateOf(false) }
    var showTransportMenu by remember { mutableStateOf(false) }
    var showAvailabilityMenu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    val protocolOptions = listOf("Все") + profiles.flatMap { p -> listOf(p.protocol, extractProfileDetails(p).protocol,
        if (p.raw.contains("vmess", ignoreCase = true)) "VMess" else "") }
        .map { value -> when (value.trim().replace(Regex("[^A-Za-z0-9]"), "").uppercase()) {
            "VMESS" -> "VMess"; "VLESS" -> "VLESS"; "TROJAN" -> "Trojan"; "SHADOWSOCKS", "SS" -> "Shadowsocks"
            "HYSTERIA2", "HY2" -> "Hysteria2"; "TUIC" -> "TUIC"; "WIREGUARD", "WG" -> "WireGuard"
            else -> value.trim()
        } }
        .filter { it.isNotBlank() }.distinctBy { it.lowercase() }.sorted()
    val transportOptions = listOf("Все") + profiles.map { extractProfileDetails(it).transport }.distinct().sorted()
    // Re-sort immediately after each result arrives, including while Ping All is still running.
    val orderResults = pingResults
    val standaloneProfiles = profiles.filter { it.sourceId == null }
    val displayedProfiles = remember(standaloneProfiles, pingResults, sortMode, searchText, protocolFilter, transportFilter, availabilityFilter) {
        val filtered = standaloneProfiles.filter { p ->
            val d = extractProfileDetails(p)
            val queryMatch = searchText.isBlank() || listOf(displayServerName(p.name), p.name, p.address, d.protocol, d.transport, d.security, d.endpoint)
                .any { it.contains(searchText.trim(), ignoreCase = true) }
            val normalizeProtocol: (String) -> String = { value -> when (value.trim().replace(Regex("[^A-Za-z0-9]"), "").uppercase()) { "VMESS" -> "vmess"; "VLESS" -> "vless"; "TROJAN" -> "trojan"; "SHADOWSOCKS", "SS" -> "shadowsocks"; "HYSTERIA2", "HY2" -> "hysteria2"; "TUIC" -> "tuic"; "WIREGUARD", "WG" -> "wireguard"; else -> value.trim().lowercase() } }
            val protocolMatch = protocolFilter == "Все" || normalizeProtocol(d.protocol) == normalizeProtocol(protocolFilter) || normalizeProtocol(p.protocol) == normalizeProtocol(protocolFilter)
            val transportMatch = transportFilter == "Все" || d.transport.equals(transportFilter, true)
            val result = orderResults[p.id]
            val availabilityMatch = when (availabilityFilter) {
                "Доступные" -> result?.success == true
                "Недоступные" -> result != null && !result.success
                "Не проверены" -> result == null
                else -> true
            }
            queryMatch && protocolMatch && transportMatch && availabilityMatch
        }
        when (sortMode) {
            "latency" -> filtered.sortedWith(compareBy<Profile> {
                val r = orderResults[it.id]
                when { r == null -> 2; r.success && r.delayMs != null -> 0; else -> 1 }
            }.thenBy { orderResults[it.id]?.delayMs ?: Long.MAX_VALUE })
            "name" -> filtered.sortedBy { it.name.lowercase() }
            "protocol" -> filtered.sortedBy { extractProfileDetails(it).protocol.lowercase() }
            "address" -> filtered.sortedBy { it.address.lowercase() }
            else -> filtered
        }
    }
    val activeFilters = listOf(protocolFilter != "Все", transportFilter != "Все", availabilityFilter != "Все", searchText.isNotBlank()).count { it }

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding().padding(top = 8.dp).padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp), contentPadding = PaddingValues(bottom = 112.dp)) {
        item { Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Профили", color = White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text("${profiles.size} серверов · ${subscriptions.size} подписок", color = Muted, fontSize = 12.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(c(0xFF242A32, 0xFFE7E9ED))
                    .combinedClickable(enabled = !pingAllBusy && profiles.isNotEmpty(), onClick = onPingAll, onLongClick = onPingAllLongPress), contentAlignment = Alignment.Center) {
                    if (pingAllBusy) PingPulse() else Text("↻", color = White, fontSize = 19.sp, fontWeight = FontWeight.Medium)
                }
                TextButton(onClick = { filtersExpanded = !filtersExpanded }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)) {
                    Text("☷${if (activeFilters > 0) " $activeFilters" else ""}", color = if (filtersExpanded) White else Muted, fontSize = 13.sp)
                }
                TextButton(onClick = onImport) { Text("+ Добавить", color = White, fontWeight = FontWeight.SemiBold) }
            }
        }
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = searchText, onValueChange = { searchText = it },
            modifier = Modifier.fillMaxWidth(.74f).align(Alignment.Start),
            placeholder = { Text("⌕  Поиск серверов…", color = Muted, fontSize = 12.sp) },
            singleLine = true, shape = RoundedCornerShape(13.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = White, unfocusedTextColor = White,
                focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                cursorColor = White, focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent
            )
        )
        Spacer(Modifier.height(7.dp))
        Row(Modifier.fillMaxWidth(.90f).align(Alignment.Start).padding(vertical = 1.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Все") .plus(protocolOptions.filter { it != "Все" }).take(if (proMode) 6 else 4).forEach { option ->
                val selectedFilter = protocolFilter == option
                Surface(
                    modifier = Modifier.weight(1f).heightIn(min = 34.dp).clickable { protocolFilter = option },
                    color = if (selectedFilter) c(0xFF30353D, 0xFFDDE1E7) else Color.Transparent,
                    shape = RoundedCornerShape(11.dp)
                ) {
                    Box(Modifier.padding(horizontal = 2.dp, vertical = 7.dp), contentAlignment = Alignment.Center) {
                        Text(option, color = if (selectedFilter) White else Muted, fontSize = if (option.length > 9) 9.sp else 10.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (selectedFilter) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        if (filtersExpanded) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    TextButton(onClick = { sortMenu = true }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("Сортировка ▾", color = White, fontSize = 9.sp)
                    }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        listOf("latency" to "По задержке", "name" to "По имени", "protocol" to "По протоколу", "address" to "По адресу", "original" to "Исходный порядок").forEach { (key, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { onSortChange(key); sortMenu = false })
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.weight(1f)) {
                    FilterPill("Протокол", protocolFilter, { showProtocolMenu = true })
                    DropdownMenu(showProtocolMenu, { showProtocolMenu = false }) {
                        protocolOptions.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { protocolFilter = option; showProtocolMenu = false }) }
                    }
                }
                Box(Modifier.weight(1f)) {
                    FilterPill("Транспорт", transportFilter, { showTransportMenu = true })
                    DropdownMenu(showTransportMenu, { showTransportMenu = false }) {
                        transportOptions.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { transportFilter = option; showTransportMenu = false }) }
                    }
                }
                Box(Modifier.weight(1f)) {
                    FilterPill("Статус", availabilityFilter, { showAvailabilityMenu = true })
                    DropdownMenu(showAvailabilityMenu, { showAvailabilityMenu = false }) {
                        listOf("Все", "Доступные", "Недоступные", "Не проверены").forEach { option ->
                            DropdownMenuItem(text = { Text(option) }, onClick = { availabilityFilter = option; showAvailabilityMenu = false })
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${displayedProfiles.size} / ${profiles.size} серверов", color = Muted, fontSize = 9.sp)
                TextButton(onClick = { searchText = ""; protocolFilter = "Все"; transportFilter = "Все"; availabilityFilter = "Все"; onSortChange("original") }) {
                    Text("Сбросить", color = Muted, fontSize = 9.sp)
                }
            }
        }

                } }

            if (presets.isNotEmpty()) {
                item { SectionLabel("ПРЕСЕТЫ", "${presets.size}") }
                items(presets, key = { "preset-${it.id}" }) { preset ->
                    Row(Modifier.fillMaxWidth().animateItem().liquidGlass(RoundedCornerShape(14.dp))
                        .clickable { onRunPreset(preset) }.padding(horizontal = 13.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("◉", color = White, fontSize = 18.sp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(preset.name, color = White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                if (activePresetName == preset.name) Text("АКТИВЕН", color = Accent, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(buildString { append(if (preset.strategy == "selected") "Текущий сервер" else "Выбор по задержке"); if (preset.protocol != "Все") append(" · ${preset.protocol}"); if (preset.autoSwitch) append(" · авто") }, color = Muted, fontSize = 10.sp)
                        }
                        Text(if (activePresetName == preset.name) "ИСПОЛЬЗУЕТСЯ" else "ЗАПУСТИТЬ  ›", color = if (activePresetName == preset.name) Accent else White, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (subscriptions.isNotEmpty()) {
                item { SectionLabel("ПОДПИСКИ", "${subscriptions.size}") }
                items(subscriptions, key = { "sub-${it.id}" }) { sub ->
                    val expanded = expandedSubscription == sub.id
                    Column(Modifier.fillMaxWidth().liquidGlass(RoundedCornerShape(16.dp))
                        .border(1.dp, c(0xFF343B45, 0xFFDCE0E5), RoundedCornerShape(16.dp))) {
                        Row(Modifier.fillMaxWidth().clickable { expandedSubscription = if (expanded) null else sub.id }
                            .padding(horizontal = 13.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (expanded) "⌄" else "›", color = Muted, fontSize = 19.sp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(sub.name, color = White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text("${profiles.count { it.sourceId == sub.id }} серверов · подписка", color = Muted, fontSize = 10.sp)
                            }
                            if (proMode) {
                                IconAction("↻", "Обновить подписку", onClick = { onRefresh(sub) })
                                Box {
                                    IconAction("⋯", "Действия подписки", onClick = { subscriptionMenuTarget = sub })
                                    DropdownMenu(expanded = subscriptionMenuTarget?.id == sub.id, onDismissRequest = { subscriptionMenuTarget = null }) {
                                        DropdownMenuItem(text = { Text("Проверить подписку") }, onClick = { onTestSubscription(sub); subscriptionMenuTarget = null })
                                        DropdownMenuItem(text = { Text("Обновить подписку") }, onClick = { onRefresh(sub); subscriptionMenuTarget = null })
                                        DropdownMenuItem(text = { Text("Удалить подписку") }, onClick = { deleteSubTarget = sub; subscriptionMenuTarget = null })
                                    }
                                }
                            } else {
                                TextButton(onClick = { onRefresh(sub) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                    Text("Обновить", color = Muted, fontSize = 10.sp)
                                }
                            }
                        }
                        if (expanded) {
                            HorizontalDivider(color = c(0xFF252A32, 0xFFDCE0E5))
                            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                if (!sub.profileTitle.isNullOrBlank()) Text(sub.profileTitle, color = White, fontSize = 11.sp)
                                if (!sub.announcement.isNullOrBlank()) Text(sub.announcement, color = Muted, fontSize = 11.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                SubscriptionBanner(sub.bannerUrl.orEmpty(), sub.profileTitle?.takeIf { it.isNotBlank() } ?: sub.name)
                                val used = (sub.uploadBytes ?: 0L) + (sub.downloadBytes ?: 0L)
                                if (sub.uploadBytes != null || sub.downloadBytes != null || sub.totalBytes != null)
                                    Text("Трафик: ${formatBytes(used)} / ${sub.totalBytes?.let(::formatBytes) ?: "∞"}", color = Muted, fontSize = 10.sp)
                                sub.expireAt?.takeIf { it > 0L }?.let { Text("Действует до: ${formatExpiry(it)}", color = Muted, fontSize = 10.sp) }
                                sub.updateInterval?.takeIf { it > 0 }?.let { Text("Обновление: каждые $it мин.", color = Muted, fontSize = 10.sp) }
                                val context = LocalContext.current
                                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    sub.webPageUrl?.let { Text("Сайт подписки", color = White, fontSize = 10.sp, modifier = Modifier.clickable { openExternalUrl(context, it) }) }
                                    sub.supportUrl?.let { Text("Поддержка", color = White, fontSize = 10.sp, modifier = Modifier.clickable { openExternalUrl(context, it) }) }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { onTestSubscription(sub) }) { Text("Проверить", color = Muted, fontSize = 10.sp) }
                                    TextButton(onClick = { onRefresh(sub) }) { Text("Обновить", color = White, fontSize = 10.sp) }
                                    TextButton(onClick = { deleteSubTarget = sub }) { Text("Удалить", color = Muted, fontSize = 10.sp) }
                                }
                                val subscriptionProfiles = profiles.filter { it.sourceId == sub.id }
                                if (subscriptionProfiles.isNotEmpty()) {
                                    HorizontalDivider(color = c(0xFF252A32, 0xFFDCE0E5))
                                    Text("СЕРВЕРА ПОДПИСКИ · ${subscriptionProfiles.size}", color = Muted, fontSize = 9.sp, letterSpacing = .8.sp)
                                    subscriptionProfiles.forEach { server ->
                                        val serverDetails = remember(server.raw, server.protocol, server.address) { extractProfileDetails(server) }
                                        val serverExpanded = expandedProfile == server.id
                                        val serverPing = pingResults[server.id]
                                        Column(
                                            Modifier.fillMaxWidth()
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(if (server.id == selected) c(0x28252B33, 0x55E9EDF2) else Color.Transparent)
                                                .border(1.dp, if (server.id == selected) c(0xFF59616B, 0xFFCCD2DA) else c(0x222F3742, 0x22AEB6C1), RoundedCornerShape(11.dp))
                                        ) {
                                            Row(
                                                Modifier.fillMaxWidth().padding(horizontal = 7.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(Modifier.size(if (proMode) 34.dp else 30.dp).clip(RoundedCornerShape(9.dp)).background(c(0xFF1A1E24, 0xFFEDF0F3)), contentAlignment = Alignment.Center) {
                                                    val flag = leadingServerEmoji(server.name)
                                                    Text(flag ?: protocolGlyph(server.protocol), color = Muted, fontSize = if (flag != null) 18.sp else 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                Column(Modifier.weight(1f).clickable { onSelect(server.id) }) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                        Text(displayServerName(server.name), color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        if (server.id == selected) Text("●", color = Accent, fontSize = 8.sp)
                                                    }
                                                    Text(if (proMode) "${serverDetails.protocol} · ${serverDetails.transport} · ${serverDetails.security}" else serverDetails.protocol,
                                                        color = Muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    if (proMode) Text(serverDetails.endpoint, color = Muted, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                                Spacer(Modifier.width(5.dp))
                                                if (pingingIds[server.id] == true) {
                                                    PingPulse()
                                                } else if (serverPing != null) {
                                                    Text(if (serverPing.success && serverPing.delayMs != null) "${serverPing.delayMs} ms" else "N/A",
                                                        color = if (serverPing.success) White else Muted, fontSize = 9.sp, fontWeight = FontWeight.Medium)
                                                }
                                                Text("Пинг", color = Accent, fontSize = 9.sp,
                                                    modifier = Modifier.combinedClickable(
                                                        onClick = { onPingProfile(server) },
                                                        onLongClick = { onPingProfileLongPress(server) }
                                                    ).padding(horizontal = 5.dp, vertical = 7.dp))
                                                if (proMode) {
                                                    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(Surface2).clickable {
                                                        expandedProfile = if (serverExpanded) null else server.id
                                                    }.padding(horizontal = 7.dp, vertical = 6.dp)) {
                                                        Text(if (serverExpanded) "−" else "+", color = Muted, fontSize = 12.sp)
                                                    }
                                                }
                                                Box {
                                                    IconAction("⋮", "Действия сервера", onClick = { menuTarget = server })
                                                    DropdownMenu(expanded = menuTarget?.id == server.id, onDismissRequest = { menuTarget = null }) {
                                                        DropdownMenuItem(text = { Text("Удалить") }, onClick = { deleteTarget = server; menuTarget = null })
                                                        DropdownMenuItem(text = { Text("Показать конфиг") }, onClick = { configTarget = server; menuTarget = null })
                                                        DropdownMenuItem(text = { Text("Пинг") }, onClick = { onPingProfile(server); menuTarget = null })
                                                        DropdownMenuItem(text = { Text("Проверить подключение") }, onClick = { onConnectProfile(server); menuTarget = null })
                                                        DropdownMenuItem(text = { Text("Скопировать URL") }, onClick = {
                                                            val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                                            clip.setPrimaryClip(ClipData.newPlainText("Helium server URL", server.raw)); menuTarget = null
                                                        })
                                                        DropdownMenuItem(text = { Text("Показать QR-код") }, onClick = { qrTarget = server; menuTarget = null })
                                                    }
                                                }
                                            }
                                            if (proMode && serverExpanded) {
                                                HorizontalDivider(color = c(0xFF2A3038, 0xFFDADFE5))
                                                Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                                                        InfoChip("ПРОТОКОЛ", serverDetails.protocol, Modifier.weight(1f))
                                                        InfoChip("ТРАНСПОРТ", serverDetails.transport, Modifier.weight(1f))
                                                        InfoChip("ЗАЩИТА", serverDetails.security, Modifier.weight(1f))
                                                    }
                                                    DetailLine("Адрес", serverDetails.endpoint)
                                                    DetailLine("Шифрование", serverDetails.encryption)
                                                    DetailLine("TLS / Reality", serverDetails.tlsDetails)
                                                    DetailLine("Flow", serverDetails.flow)
                                                    DetailLine("SNI", serverDetails.serverName)
                                                    DetailLine("Fingerprint", serverDetails.fingerprint)
                                                    DetailLine("DNS", dnsSummary(server.engineConfig))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { SectionLabel("СЕРВЕРЫ", "${displayedProfiles.size}") }
            items(displayedProfiles, key = { it.id }) { profile ->
                val details = remember(profile.raw, profile.protocol, profile.address) { extractProfileDetails(profile) }
                val isSelected = profile.id == selected
                val isExpanded = expandedProfile == profile.id
                Column(Modifier.fillMaxWidth().animateItem()
                    .liquidGlass(RoundedCornerShape(15.dp))
                    .then(if (isSelected) Modifier.background(c(0x4520242A, 0x55EDF0F4), RoundedCornerShape(15.dp)) else Modifier)
                    .border(1.dp, if (isSelected) c(0xFF59616B, 0xFF8D96A1) else c(0xFF343B45, 0xFFE0E4E9), RoundedCornerShape(15.dp))) {
                    Row(Modifier.fillMaxWidth().clickable {
                        if (isSelected) {
                            if (proMode) expandedProfile = if (isExpanded) null else profile.id
                        } else onSelect(profile.id)
                    }.padding(horizontal = 12.dp, vertical = if (proMode) 12.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(if (proMode) 38.dp else 34.dp).background(c(0xFF1A1E24, 0xFFEDF0F3), RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                            val leadingEmoji = leadingServerEmoji(profile.name)
                            Text(leadingEmoji ?: protocolGlyph(profile.protocol), color = if (isSelected) White else Muted, fontWeight = FontWeight.Bold, fontSize = if (leadingEmoji != null) 19.sp else 11.sp)
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(displayServerName(profile.name), color = White, fontWeight = FontWeight.SemiBold, fontSize = if (proMode) 14.sp else 13.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (isSelected) Text("●", color = White, fontSize = 8.sp)
                            }
                            Text(if (proMode) "${details.protocol} · ${details.transport} · ${details.security}" else details.protocol,
                                color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (proMode) Text(details.endpoint, color = Muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.width(7.dp))
                        val ping = pingResults[profile.id]
                        if (pingingIds[profile.id] == true) {
                            PingPulse()
                        } else if (ping != null) {
                            Text(
                                when {
                                    ping.success && ping.delayMs != null -> "${ping.delayMs} ms"
                                    else -> "N/A"
                                },
                                color = if (ping.success) White else Muted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            "Пинг",
                            color = Accent,
                            fontSize = 9.sp,
                            modifier = Modifier.combinedClickable(
                                onClick = { onPingProfile(profile) },
                                onLongClick = { onPingProfileLongPress(profile) }
                            ).padding(horizontal = 5.dp, vertical = 7.dp)
                        )
                        if (proMode) {
                            Box(
                                Modifier.clip(RoundedCornerShape(9.dp))
                                    .background(Surface2)
                                    .clickable { expandedProfile = if (isExpanded) null else profile.id }
                                    .padding(horizontal = 8.dp, vertical = 7.dp)
                            ) {
                                Text(if (isExpanded) "−" else "+", color = Muted,
                                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Box {
                            IconAction("⋮", "Действия сервера", onClick = { menuTarget = profile })
                            DropdownMenu(expanded = menuTarget?.id == profile.id, onDismissRequest = { menuTarget = null }) {
                                DropdownMenuItem(text = { Text("Удалить") }, onClick = { deleteTarget = profile; menuTarget = null })
                                DropdownMenuItem(text = { Text("Показать конфиг") }, onClick = { configTarget = profile; menuTarget = null })
                                DropdownMenuItem(text = { Text("Пинг") }, onClick = { onPingProfile(profile); menuTarget = null })
                                DropdownMenuItem(text = { Text("Проверить подключение") }, onClick = { onConnectProfile(profile); menuTarget = null })
                                DropdownMenuItem(text = { Text("Скопировать URL") }, onClick = {
                                    val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    clip.setPrimaryClip(ClipData.newPlainText("Helium server URL", profile.raw))
                                    menuTarget = null
                                })
                                DropdownMenuItem(text = { Text("Показать QR-код") }, onClick = { qrTarget = profile; menuTarget = null })
                            }
                        }
                    }
                    if (proMode && isExpanded) {
                        HorizontalDivider(color = c(0xFF2A3038, 0xFFDADFE5))
                        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                InfoChip("ПРОТОКОЛ", details.protocol, Modifier.weight(1f))
                                InfoChip("ТРАНСПОРТ", details.transport, Modifier.weight(1f))
                                InfoChip("ЗАЩИТА", details.security, Modifier.weight(1f))
                            }
                            DetailLine("Адрес", details.endpoint)
                            DetailLine("Шифрование", details.encryption)
                            DetailLine("TLS / Reality", details.tlsDetails)
                            DetailLine("Flow", details.flow)
                            DetailLine("SNI", details.serverName)
                            DetailLine("Fingerprint", details.fingerprint)
                            DetailLine("DNS", dnsSummary(profile.engineConfig))
                        }
                    }
                }
            }
            if (profiles.isEmpty() && subscriptions.isEmpty()) item {
                Box(Modifier.fillMaxWidth().padding(top = 55.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Пока нет конфигураций", color = White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text("Добавьте ссылку или подписку", color = Muted, fontSize = 12.sp)
                    }
                }
            }
            if (displayedProfiles.isEmpty() && profiles.isNotEmpty()) item {
                Text("По выбранным фильтрам серверов нет", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(18.dp))
            }
        
    }
    configTarget?.let { target ->
        AlertDialog(onDismissRequest = { configTarget = null }, containerColor = Surface,
            title = { Text("Конфигурация", color = White) },
            text = {
                val configText = target.engineConfig?.takeIf { it.isNotBlank() } ?: target.raw
                val prettyConfig = remember(configText) { formatJsonForDisplay(configText) }
                Text(highlightJson(prettyConfig), fontSize = 10.sp, lineHeight = 14.sp,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
            },
            confirmButton = { TextButton(onClick = {
                val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clip.setPrimaryClip(ClipData.newPlainText("Helium config", target.engineConfig?.takeIf { it.isNotBlank() } ?: target.raw))
                configTarget = null
            }) { Text("Копировать", color = White) } },
            dismissButton = { TextButton(onClick = { configTarget = null }) { Text("Закрыть", color = Muted) } })
    }
    qrTarget?.let { target ->
        AlertDialog(onDismissRequest = { qrTarget = null }, containerColor = Surface,
            title = { Text("Поделиться сервером", color = White) },
            text = { Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val qr = remember(target.id) { createQrBitmap(target.raw) }
                if (qr != null) Image(bitmap = qr.asImageBitmap(), contentDescription = "QR-код конфигурации", modifier = Modifier.size(220.dp).background(Color.White).padding(8.dp))
                else Text("Не удалось сформировать QR-код", color = Muted)
                Text(displayServerName(target.name), color = White, fontSize = 12.sp)
            } },
            confirmButton = { TextButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, target.raw)
                context.startActivity(Intent.createChooser(send, "Поделиться конфигурацией"))
            }) { Text("Поделиться", color = White) } },
            dismissButton = { TextButton(onClick = { qrTarget = null }) { Text("Закрыть", color = Muted) } })
    }
    deleteTarget?.let { target ->
        AlertDialog(onDismissRequest = { deleteTarget = null }, containerColor = Surface,
            title = { Text("Удалить конфигурацию?", color = White) },
            text = { Text("Конфигурация «${displayServerName(target.name)}» будет удалена из списка. Это действие нельзя отменить.", color = Muted) },
            confirmButton = { TextButton(onClick = { onDelete(target.id); deleteTarget = null }) { Text("Удалить", color = White) } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Отмена", color = Muted) } })
    }
    deleteSubTarget?.let { target ->
        AlertDialog(onDismissRequest = { deleteSubTarget = null }, containerColor = Surface,
            title = { Text("Удалить подписку?", color = White) },
            text = { Text("Подписка «${target.name}» и все ${profiles.count { it.sourceId == target.id }} связанных конфигураций будут удалены.", color = Muted) },
            confirmButton = { TextButton(onClick = { onDeleteSubscription(target); deleteSubTarget = null }) { Text("Удалить всё", color = White) } },
            dismissButton = { TextButton(onClick = { deleteSubTarget = null }) { Text("Отмена", color = Muted) } })
    }
}

private fun formatUiRate(value: Long): String {
    val v = value.coerceAtLeast(0L)
    return when {
        v >= 1_000_000L -> String.format(java.util.Locale.US, "%.1f MB/s", v / 1_000_000.0)
        v >= 1_000L -> String.format(java.util.Locale.US, "%.0f KB/s", v / 1_000.0)
        else -> "$v B/s"
    }
}

@Composable private fun TrafficMiniChart(download: List<Long>, upload: List<Long>, modifier: Modifier = Modifier, rangeLabel: String = "5м") {
    Column(modifier.background(c(0xA0161B22, 0xBFFFFFFF), RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(6.dp).background(White, CircleShape))
                    Text("↓ ${formatUiRate(download.lastOrNull() ?: 0L)}", color = White, fontSize = 9.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(6.dp).background(c(0xFF89939F, 0xFF596574), CircleShape))
                    Text("↑ ${formatUiRate(upload.lastOrNull() ?: 0L)}", color = Muted, fontSize = 9.sp)
                }
            }
            Text("LIVE · $rangeLabel", color = Muted, fontSize = 8.sp, letterSpacing = .8.sp)
        }
        Spacer(Modifier.height(5.dp))
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().weight(1f)) {
        val left = 5.dp.toPx()
        val right = size.width - 5.dp.toPx()
        val top = 7.dp.toPx()
        val bottom = size.height - 12.dp.toPx()
        val plotHeight = (bottom - top).coerceAtLeast(1f)
        val plotWidth = (right - left).coerceAtLeast(1f)
        val maxValue = (download + upload).maxOrNull()?.coerceAtLeast(1L)?.toFloat() ?: 1f
        // Fine horizontal and vertical grid makes small traffic changes easier to read.
        for (i in 0..4) {
            val y = top + plotHeight * i / 4f
            drawLine(c(0x334D5662, 0x333C4652), Offset(left, y), Offset(right, y), 1.dp.toPx())
        }
        for (i in 0..6) {
            val x = left + plotWidth * i / 6f
            drawLine(c(0x224D5662, 0x223C4652), Offset(x, top), Offset(x, bottom), .7.dp.toPx())
        }
        fun series(values: List<Long>, color: Color, stroke: Float) {
            if (values.size < 2) return
            val points = values.mapIndexed { index, value ->
                Offset(left + plotWidth * index / (values.size - 1).toFloat(), bottom - (value.coerceAtLeast(0L) / maxValue) * plotHeight)
            }
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(path, color, style = Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            points.forEachIndexed { i, point ->
                if (i == points.lastIndex || i % 6 == 0) {
                    drawCircle(color.copy(alpha = .22f), radius = 4.dp.toPx(), center = point)
                    drawCircle(color, radius = 1.8.dp.toPx(), center = point)
                }
            }
        }
        series(download, White, 2.dp.toPx())
        series(upload, c(0xFF89939F, 0xFF596574), 1.7.dp.toPx())
        // Current-value markers at the right edge.
        listOf(download.lastOrNull(), upload.lastOrNull()).forEachIndexed { index, value ->
            if (value != null) {
                val y = bottom - (value.coerceAtLeast(0L) / maxValue) * plotHeight
                drawCircle(if (index == 0) White else c(0xFF89939F, 0xFF596574), 3.dp.toPx(), Offset(right, y))
            }
        }
        }
    }
}

@Composable private fun SectionLabel(title: String, count: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Muted, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(8.dp))
        Text(count, color = Muted, fontSize = 10.sp)
    }
}

@Composable private fun IconAction(symbol: String, description: String, onClick: () -> Unit, tint: Color = Muted) {
    IconButton(onClick = onClick, modifier = Modifier.size(34.dp)) {
        Text(symbol, color = tint, fontSize = 19.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable private fun InfoChip(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.background(Surface2.copy(alpha = .72f), RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 6.dp)) {
        Text(label, color = Muted, fontSize = 7.sp, letterSpacing = .45.sp, maxLines = 1)
        Text(value, color = White, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Text(label, color = Muted, fontSize = 11.sp, modifier = Modifier.width(112.dp))
        Text(value, color = White, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}


private fun dnsSummary(engineConfig: String?): String {
    if (engineConfig.isNullOrBlank()) return "По умолчанию"
    return runCatching {
        val dns = org.json.JSONObject(engineConfig).optJSONObject("dns") ?: return@runCatching "По умолчанию"
        val servers = dns.optJSONArray("servers")
        val serverNames = servers?.let { array ->
            (0 until array.length()).mapNotNull { i ->
                when (val item = array.opt(i)) {
                    is String -> item.takeIf { it.isNotBlank() }
                    is org.json.JSONObject -> item.optString("address").takeIf { it.isNotBlank() }
                    else -> null
                }
            }.joinToString(", ")
        }.orEmpty()
        val strategy = dns.optString("queryStrategy").takeIf { it.isNotBlank() }
        listOf(serverNames, strategy?.let { "стратегия $it" }).filterNotNull().filter { it.isNotBlank() }
            .joinToString(" · ").ifBlank { "Настройки DNS заданы в JSON" }
    }.getOrDefault("Настройки DNS заданы в JSON")
}

private data class ProfileDetails(
    val protocol: String, val transport: String, val security: String, val endpoint: String,
    val encryption: String, val tlsDetails: String, val flow: String,
    val serverName: String, val fingerprint: String, val extra: String
)

/** Returns the first complete emoji grapheme (including flags, skin tones and ZWJ sequences). */
private fun leadingServerEmoji(name: String): String? {
    val value = name.trimStart()
    if (value.isEmpty()) return null
    val cps = value.codePoints().toArray()
    if (cps.isEmpty()) return null
    fun isEmojiBase(cp: Int): Boolean = cp in 0x1F000..0x1FAFF || cp in 0x2600..0x27BF ||
        cp in 0x1F1E6..0x1F1FF || Character.getType(cp) == Character.OTHER_SYMBOL.toInt()
    if (!isEmojiBase(cps[0])) return null
    var end = Character.charCount(cps[0])
    var i = 1
    // Regional-indicator flags consist of exactly two regional indicator code points.
    if (cps[0] in 0x1F1E6..0x1F1FF && i < cps.size && cps[i] in 0x1F1E6..0x1F1FF) {
        end += Character.charCount(cps[i]); i++
    }
    while (i < cps.size) {
        val cp = cps[i]
        if (cp == 0xFE0F || cp == 0xFE0E || cp in 0x1F3FB..0x1F3FF || cp == 0x20E3) {
            end += Character.charCount(cp); i++; continue
        }
        if (cp == 0x200D && i + 1 < cps.size) {
            end += Character.charCount(cp) + Character.charCount(cps[i + 1]); i += 2; continue
        }
        break
    }
    return value.substring(0, end)
}

private fun displayServerName(name: String): String {
    val trimmed = name.trim()
    val emoji = leadingServerEmoji(trimmed) ?: return trimmed
    return trimmed.removePrefix(emoji).trimStart(' ', '-', '—', '|', '·', ':').ifBlank { "Без названия" }
}


private fun protocolGlyph(protocol: String): String = when (protocol.uppercase()) {
    "VLESS" -> "VL"; "VMESS" -> "VM"; "TROJAN" -> "TR"; "SHADOWSOCKS" -> "SS"
    "HYSTERIA2" -> "H2"; "TUIC" -> "TU"; "WIREGUARD" -> "WG"; "SOCKS" -> "SO"
    "HTTP" -> "HT"; else -> protocol.take(2).uppercase()
}

private fun extractProfileDetails(profile: Profile): ProfileDetails {
    val raw = profile.raw.trim()
    val json = runCatching { org.json.JSONObject(raw) }.getOrNull()
    if (json != null && json.has("protocol")) {
        val protocol = json.optString("protocol", profile.protocol).uppercase()
        val settings = json.optJSONObject("settings") ?: org.json.JSONObject()
        val stream = json.optJSONObject("streamSettings") ?: org.json.JSONObject()
        val networkRaw = stream.optString("network").ifBlank { "tcp" }
        val network = when (networkRaw.lowercase()) {
            "xhttp" -> "XHTTP"
            "grpc" -> "gRPC"
            "ws" -> "WebSocket"
            "httpupgrade" -> "HTTP Upgrade"
            "mkcp" -> "mKCP"
            else -> networkRaw.uppercase()
        }
        val securityRaw = stream.optString("security").ifBlank { "none" }
        val security = securityRaw.uppercase()
        val hostPort = xrayEndpoint(settings, profile.address)
        val tls = stream.optJSONObject("tlsSettings")
        val reality = stream.optJSONObject("realitySettings")
        val tlsSettings = reality ?: tls
        val sni = tlsSettings?.optString("serverName")?.takeIf { it.isNotBlank() } ?: "Не задан"
        val fp = tlsSettings?.optString("fingerprint")?.takeIf { it.isNotBlank() } ?: "Не задан"
        val users = settings.optJSONArray("vnext")?.optJSONObject(0)?.optJSONArray("users")?.optJSONObject(0)
            ?: settings.optJSONArray("servers")?.optJSONObject(0)
        val encryption = when (protocol.lowercase()) {
            "trojan" -> "Пароль (Trojan)"
            "vless" -> users?.optString("encryption")?.takeIf { it.isNotBlank() } ?: "none"
            "vmess" -> users?.optString("security")?.takeIf { it.isNotBlank() }
                ?: settings.optString("security").takeIf { it.isNotBlank() } ?: "auto"
            "shadowsocks" -> settings.optString("method").takeIf { it.isNotBlank() }
                ?: users?.optString("method")?.takeIf { it.isNotBlank() } ?: "Не указано"
            else -> users?.optString("encryption")?.takeIf { it.isNotBlank() } ?: "Не указано"
        }
        val flow = users?.optString("flow")?.takeIf { it.isNotBlank() } ?: "—"
        val xhttp = stream.optJSONObject("xhttpSettings")
        val ws = stream.optJSONObject("wsSettings")
        val grpc = stream.optJSONObject("grpcSettings")
        val tcp = stream.optJSONObject("tcpSettings")
        val httpUpgrade = stream.optJSONObject("httpupgradeSettings")
        val alpn = tlsSettings?.optJSONArray("alpn")?.let { a ->
            (0 until a.length()).mapNotNull { a.optString(it).takeIf(String::isNotBlank) }.joinToString(", ")
        }?.ifBlank { null } ?: "Не задан"
        val finalmask = stream.optJSONObject("finalmask")
        val tcpMask = finalmask?.optJSONArray("tcp")?.optJSONObject(0)
        val extra = buildList<String> {
            if (securityRaw.equals("tls", true) || securityRaw.equals("reality", true)) add("ALPN: $alpn")
            when (networkRaw.lowercase()) {
                "xhttp" -> {
                    xhttp?.optString("mode")?.takeIf { it.isNotBlank() }?.let { add("XHTTP mode: $it") }
                    xhttp?.optString("path")?.takeIf { it.isNotBlank() }?.let { add("Path: $it") }
                    xhttp?.optString("host")?.takeIf { it.isNotBlank() }?.let { add("Host: $it") }
                    xhttp?.optString("xPaddingBytes")?.takeIf { it.isNotBlank() }?.let { add("Padding: $it") }
                }
                "ws" -> {
                    ws?.optString("path")?.takeIf { it.isNotBlank() }?.let { add("WS path: $it") }
                    ws?.optJSONObject("headers")?.let { h ->
                        h.optString("Host").takeIf { it.isNotBlank() }?.let { add("WS Host: $it") }
                    }
                }
                "grpc" -> grpc?.optString("serviceName")?.takeIf { it.isNotBlank() }?.let { add("gRPC service: $it") }
                "httpupgrade" -> {
                    httpUpgrade?.optString("path")?.takeIf { it.isNotBlank() }?.let { add("HTTP Upgrade path: $it") }
                    httpUpgrade?.optString("host")?.takeIf { it.isNotBlank() }?.let { add("HTTP Upgrade Host: $it") }
                }
                "tcp" -> tcp?.optJSONObject("header")?.optString("type")?.takeIf { it.isNotBlank() }?.let { add("TCP header: $it") }
            }
            reality?.optString("publicKey")?.takeIf { it.isNotBlank() }?.let { add("Reality public key: ${it.take(12)}…") }
            reality?.optString("shortId")?.takeIf { it.isNotBlank() }?.let { add("Short ID: $it") }
            if (tcpMask != null) {
                val maskType = tcpMask.optString("type").ifBlank { "fragment" }
                add("Finalmask: $maskType")
                tcpMask.optJSONObject("settings")?.let { mask ->
                    mask.optString("packets").takeIf { it.isNotBlank() }?.let { add("Fragment packets: $it") }
                    mask.optString("length").takeIf { it.isNotBlank() }?.let { add("Fragment length: $it") }
                    mask.optString("delay").takeIf { it.isNotBlank() }?.let { add("Fragment delay: $it") }
                }
            }
        }.joinToString(" · ").ifBlank { "—" }
        val tlsLabel = when (securityRaw.lowercase()) {
            "reality" -> "Reality"
            "tls" -> "TLS"
            "none" -> "Без TLS"
            else -> securityRaw.uppercase()
        }
        return ProfileDetails(protocol, network, security, hostPort, encryption, tlsLabel, flow, sni, fp, extra)
    }

    val uri = runCatching { java.net.URI(raw) }.getOrNull()
    if (uri != null) {
        val scheme = uri.scheme?.lowercase().orEmpty()
        val query = parseQuery(uri.rawQuery)
        val host = uri.host ?: profile.address
        val port = if (uri.port > 0) ":${uri.port}" else ""
        val endpoint = "$host$port"
        val network = query["type"] ?: query["network"] ?: if (scheme == "hysteria2" || scheme == "hy2") "UDP" else "TCP"
        val security = query["security"] ?: when (scheme) {
            "vless", "vmess", "trojan" -> "TLS not specified"
            "hysteria2", "hy2", "tuic" -> "TLS"
            else -> "—"
        }
        var encryption = query["encryption"] ?: query["method"] ?: query["cipher"] ?: "—"
        val flow = query["flow"] ?: "—"
        val sni = query["sni"] ?: query["peer"] ?: "—"
        val fp = query["fp"] ?: query["fingerprint"] ?: "—"
        val extra = listOfNotNull(query["path"]?.let { "Path: $it" }, query["serviceName"]?.let { "gRPC: $it" }, query["alpn"]?.let { "ALPN: $it" }).joinToString(" · ").ifBlank { "—" }
        if (scheme == "vmess") {
            val encoded = raw.substringAfter("://", "").substringBefore("#")
            val vmess = runCatching { org.json.JSONObject(String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8)) }.getOrNull()
            if (vmess != null) {
                val vmessHost = vmess.optString("add").ifBlank { host }
                val vmessPort = vmess.optString("port").takeIf { it.isNotBlank() }
                return ProfileDetails("VMess", vmess.optString("net", "tcp").uppercase(), vmess.optString("tls", "none").uppercase(), "$vmessHost${vmessPort?.let { ":$it" } ?: ""}", vmess.optString("scy").ifBlank { "auto" }, vmess.optString("tls").ifBlank { "none" }.uppercase(), "—", vmess.optString("sni").ifBlank { "—" }, "—", "AlterId: ${vmess.optString("aid", "0")} · Host: ${vmess.optString("host").ifBlank { "—" }} · Path: ${vmess.optString("path").ifBlank { "—" }}")
            }
        }
        if (scheme == "ss") {
            val userInfo = uri.rawUserInfo.orEmpty()
            if (userInfo.contains(":")) encryption = userInfo.substringBefore(":")
            else runCatching { String(Base64.decode(userInfo, Base64.DEFAULT), Charsets.UTF_8).substringBefore(":") }.getOrNull()?.let { encryption = it }
        }
        return ProfileDetails(profile.protocol, network.uppercase(), security.uppercase(), endpoint, encryption, security.uppercase(), flow, sni, fp, extra)
    }
    return ProfileDetails(profile.protocol, "Не указан", "Не указана", profile.address, "Не указано", "—", "—", "—", "—", "Импортированная конфигурация")
}

private fun parseQuery(raw: String?): Map<String, String> = raw.orEmpty().split('&').mapNotNull { part ->
    if (part.isBlank()) return@mapNotNull null
    val key = runCatching { java.net.URLDecoder.decode(part.substringBefore('='), "UTF-8") }.getOrDefault(part.substringBefore('='))
    val value = runCatching { java.net.URLDecoder.decode(part.substringAfter('=', ""), "UTF-8") }.getOrDefault(part.substringAfter('=', ""))
    key.lowercase() to value
}.toMap()

private fun xrayEndpoint(settings: org.json.JSONObject, fallback: String): String {
    val vnext = settings.optJSONArray("vnext")?.optJSONObject(0)
    val server = settings.optJSONArray("servers")?.optJSONObject(0)
    val peer = settings.optJSONArray("peers")?.optJSONObject(0)
    val host = vnext?.optString("address")?.takeIf { it.isNotBlank() }
        ?: server?.optString("address")?.takeIf { it.isNotBlank() }
        ?: peer?.optString("address")?.takeIf { it.isNotBlank() }
        ?: settings.optString("address").takeIf { it.isNotBlank() } ?: fallback
    val port = vnext?.optInt("port", 0)?.takeIf { it > 0 }
        ?: server?.optInt("port", 0)?.takeIf { it > 0 }
        ?: peer?.optInt("port", 0)?.takeIf { it > 0 }
    return if (port != null) "$host:$port" else host
}

@Composable private fun SubscriptionBanner(value: String, title: String) {
    var bitmap by remember(value) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(value) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                require(value.isNotBlank()) { "Баннер не задан" }
                val clean = value.trim().removeSurrounding("\"")
                val bytes = when {
                    clean.startsWith("data:image/", true) -> {
                        val encoded = clean.substringAfter("base64,", clean.removePrefix("base64:"))
                        require(encoded.isNotBlank())
                        Base64.decode(encoded, Base64.DEFAULT)
                    }
                    clean.startsWith("https://", true) || clean.startsWith("http://", true) -> {
                        val parsed = URL(clean)
                        val connection = (parsed.openConnection() as HttpURLConnection).apply {
                            connectTimeout = 8000; readTimeout = 8000; instanceFollowRedirects = true
                            setRequestProperty("User-Agent", "Helium-Android/0.9")
                        }
                        try {
                            require(connection.responseCode in 200..299)
                            require(connection.contentLengthLong <= 2L * 1024L * 1024L || connection.contentLengthLong < 0)
                            connection.inputStream.use { input ->
                                val out = java.io.ByteArrayOutputStream()
                                val buffer = ByteArray(8192)
                                var total = 0
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    total += count
                                    require(total <= 2 * 1024 * 1024) { "Баннер слишком большой" }
                                    out.write(buffer, 0, count)
                                }
                                out.toByteArray()
                            }
                        } finally { connection.disconnect() }
                    }
                    else -> {
                        val encoded = clean.substringAfter("base64,", clean).replace(Regex("\\s"), "")
                        require(encoded.length in 32..(3 * 1024 * 1024))
                        runCatching { Base64.decode(encoded, Base64.DEFAULT) }
                            .recoverCatching { Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP) }.getOrThrow()
                    }
                }
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: throw IllegalArgumentException("Неизвестный формат баннера")
            }.getOrNull()
        }
    }
    if (bitmap != null) {
        Image(bitmap = bitmap!!.asImageBitmap(), contentDescription = "Баннер подписки",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(104.dp).clip(RoundedCornerShape(12.dp)))
    } else {
        // No provider banner URL: do not render a misleading placeholder banner.
    }
}


private fun formatJsonForDisplay(source: String): String {
    val text = source.trim()
    if (!(text.startsWith("{") || text.startsWith("["))) return source
    return runCatching {
        when {
            text.startsWith("{") -> org.json.JSONObject(text).toString(2)
            else -> org.json.JSONArray(text).toString(2)
        }
    }.getOrDefault(source)
}

@Composable
private fun highlightJson(source: String): androidx.compose.ui.text.AnnotatedString {
    val keyColor = Color(0xFF8AB4F8)
    val stringColor = Color(0xFFA8DDB0)
    val numberColor = Color(0xFFE8B879)
    val literalColor = Color(0xFFC7A6E8)
    val punctuationColor = Muted
    val regex = Regex("\"(?:\\\\.|[^\"\\\\])*\"(?=\\s*:)|\"(?:\\\\.|[^\"\\\\])*\"|-?\\b\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?\\b|\\b(?:true|false|null)\\b|[{}\\[\\]:,]")
    return androidx.compose.ui.text.buildAnnotatedString {
        var cursor = 0
        regex.findAll(source).forEach { match ->
            append(source.substring(cursor, match.range.first))
            val token = match.value
            val color = when {
                token.startsWith("\"") && match.range.last + 1 < source.length && source.substring(match.range.last + 1).trimStart().startsWith(":") -> keyColor
                token.startsWith("\"") -> stringColor
                token.firstOrNull()?.isDigit() == true || token.startsWith("-") -> numberColor
                token in listOf("true", "false", "null") -> literalColor
                else -> punctuationColor
            }
            pushStyle(androidx.compose.ui.text.SpanStyle(color = color))
            append(token)
            pop()
            cursor = match.range.last + 1
        }
        if (cursor < source.length) append(source.substring(cursor))
    }
}

@Composable private fun ThemeChoice(id: String, label: String, selected: Boolean, modifier: Modifier = Modifier, onSelect: (String) -> Unit) {
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(if (selected) Accent.copy(alpha = .16f) else Surface2.copy(alpha = .55f))
        .border(if (selected) 1.dp else 0.dp, if (selected) Accent.copy(alpha = .55f) else Color.Transparent, RoundedCornerShape(10.dp))
        .clickable { onSelect(id) }.padding(horizontal = 5.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
        Text(label, color = White, fontSize = 10.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, softWrap = false)
    }
}

@Composable private fun SettingsScreen(
    proMode: Boolean,
    onProModeChange: (Boolean) -> Unit,
    subscriptionCount: Int,
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    connectionState: String,
    presets: List<ConnectionPreset>,
    onSavePresets: (List<ConnectionPreset>) -> Unit
) {
    val context = LocalContext.current
    val vpnPrefs = remember { context.getSharedPreferences("helium_vpn", Context.MODE_PRIVATE) }
    var xrayVersionLabel by remember { mutableStateOf("Определение…") }
    LaunchedEffect(Unit) {
        xrayVersionLabel = withContext(Dispatchers.IO) {
            runCatching {
                val data = XrayBridge.invoke("getXrayVersion")
                data.optString("version").takeIf { it.isNotBlank() } ?: "Не предоставлена libXray"
            }.getOrDefault("Не удалось определить через API libXray")
        }
    }
    var routingMode by remember { mutableStateOf(vpnPrefs.getString("routing_mode", "all") ?: "all") }
    var routingApps by remember { mutableStateOf(vpnPrefs.getStringSet("routing_apps", emptySet())?.toSet() ?: emptySet()) }
    var showAppPicker by remember { mutableStateOf(false) }
    var showPresetFactory by remember { mutableStateOf(false) }
    var muxEnabled by remember { mutableStateOf(vpnPrefs.getBoolean("mux_enabled", false)) }
    var muxConcurrency by remember { mutableIntStateOf(vpnPrefs.getInt("mux_concurrency", 8).coerceIn(1, 128)) }
    var xudpConcurrency by remember { mutableIntStateOf(vpnPrefs.getInt("xudp_concurrency", 16).coerceIn(1, 128)) }
    var muxUdp443 by remember { mutableStateOf(vpnPrefs.getString("mux_udp443", "allow") ?: "allow") }
    var tcpFastOpen by remember { mutableStateOf(vpnPrefs.getBoolean("tcp_fast_open", false)) }
    var tcpFragmentEnabled by remember { mutableStateOf(vpnPrefs.getBoolean("tcp_fragment_enabled", false)) }
    var fragmentPackets by remember { mutableStateOf(vpnPrefs.getString("tcp_fragment_packets", "tlshello") ?: "tlshello") }
    var fragmentLengths by remember { mutableStateOf(vpnPrefs.getString("tcp_fragment_lengths", "3-5,6-8,10-20") ?: "3-5,6-8,10-20") }
    var fragmentDelays by remember { mutableStateOf(vpnPrefs.getString("tcp_fragment_delays", "10-20") ?: "10-20") }
    var udpNoiseEnabled by remember { mutableStateOf(vpnPrefs.getBoolean("udp_noise_enabled", false)) }
    var noiseBytes by remember { mutableStateOf(vpnPrefs.getString("udp_noise_bytes", "8-32") ?: "8-32") }
    var noiseReset by remember { mutableStateOf(vpnPrefs.getString("udp_noise_reset", "30-60") ?: "30-60") }
    var noiseDelay by remember { mutableStateOf(vpnPrefs.getString("udp_noise_delay", "10-20") ?: "10-20") }
    var pingType by remember { mutableStateOf(vpnPrefs.getString("ping_type", "http") ?: "http") }
    var pingTarget by remember { mutableStateOf(vpnPrefs.getString("ping_target", "https://cp.cloudflare.com/") ?: "https://cp.cloudflare.com/") }
    var pingEndpointsConfig by remember { mutableStateOf(vpnPrefs.getString("ping_endpoints", "Telegram|https://telegram.org/\\nYouTube|https://www.youtube.com/generate_204\\nDiscord|https://discord.com/app\\nCloudflare|https://cp.cloudflare.com/") ?: "") }
    var pingHttpMethod by remember { mutableStateOf(vpnPrefs.getString("ping_http_method", "HEAD") ?: "HEAD") }
    var pingSource by remember { mutableStateOf(vpnPrefs.getString("ping_source", "custom") ?: "custom") }
    var dnsMode by remember { mutableStateOf(vpnPrefs.getString("dns_mode", "subscription") ?: "subscription") }
    var dnsCustom by remember { mutableStateOf(vpnPrefs.getString("dns_custom", "1.1.1.1") ?: "1.1.1.1") }
    val updateScope = rememberCoroutineScope()
    var updateBusy by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableIntStateOf(0) }
    var updateMessage by remember { mutableStateOf("Проверяйте новые APK прямо из приложения.") }
    var latestRelease by remember { mutableStateOf<AppRelease?>(null) }
    var releaseHistory by remember { mutableStateOf<List<AppRelease>>(emptyList()) }
    var selectedRelease by remember { mutableStateOf<AppRelease?>(null) }
    var updateAvailable by remember { mutableStateOf(false) }
    val versionName = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "—" }
    val vpnActive = connectionState == "CONNECTED" || connectionState == "CONNECTING"
    var settingsTab by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 112.dp, start = 20.dp, end = 20.dp)) {
        Text("Настройки", color = White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Управление Helium и системным VPN", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        SegmentedChoice(
            options = listOf("general" to "Общие", "network" to "Сеть", "advanced" to "Дополнительно", "system" to "Система"),
            selected = listOf("general", "network", "advanced", "system")[settingsTab],
            onSelect = { settingsTab = listOf("general", "network", "advanced", "system").indexOf(it) }
        )
        Spacer(Modifier.height(18.dp))
        if (settingsTab == 0) {
        SettingsSection("ИНТЕРФЕЙС") {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Режим Pro", color = White, fontWeight = FontWeight.Medium)
                    Text(if (proMode) "Расширенные показатели и инструменты" else "Минималистичный интерфейс", color = Muted, fontSize = 11.sp)
                }
                Switch(checked = proMode, onCheckedChange = onProModeChange)
            }
            HorizontalDivider(color = Surface2)
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text("Тема оформления", color = White, fontWeight = FontWeight.Medium)
                Text(
                    when (themeMode) { "dark" -> "Тёмная"; "light" -> "Светлая"; "win98" -> "Windows 98"; "anime" -> "Аниме"; "clown" -> "Бугт-Вуги"; else -> "Как в системе" },
                    color = Muted, fontSize = 11.sp
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("system" to "Система", "dark" to "Тёмная", "light" to "Светлая").forEach { (id, label) ->
                            ThemeChoice(id, label, themeMode == id, Modifier.weight(1f), onThemeModeChange)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("win98" to "Windows 98", "anime" to "Аниме", "clown" to "Бугт-Вуги").forEach { (id, label) ->
                            ThemeChoice(id, label, themeMode == id, Modifier.weight(1f), onThemeModeChange)
                        }
                    }
                }
            }
        }
        }
        Spacer(Modifier.height(18.dp))
        if (settingsTab == 0) {
        SettingsSection("ФАБРИКА ПРЕСЕТОВ") {
            Text("Сценарии подключения объединяют выбор сервера, фильтр протокола, параметры проверки и автоматическое переключение.", color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
            presets.forEach { preset ->
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(preset.name, color = White, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                        Text(if (preset.id == "builtin-fastest") "Встроенный сценарий · проверка задержки" else "${preset.conditions.size} условий · ${if (preset.conditionLogic == "any") "OR" else "AND"} · ${if (preset.action == "connect") "подключить" else "выбрать"}", color = Muted, fontSize = 10.sp)
                    }
                    if (preset.id != "builtin-fastest") TextButton(onClick = { onSavePresets(presets.filterNot { it.id == preset.id }) }) { Text("Удалить", color = Muted, fontSize = 10.sp) }
                }
            }
            OutlinedButton(onClick = { showPresetFactory = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Text("＋ Создать сценарий", color = White, fontSize = 11.sp)
            }
        }
        }
        Spacer(Modifier.height(18.dp))
        if (settingsTab == 1) {
        SettingsSection("ПИНГ И ПРОВЕРКИ") {
            var pingTimeout by remember { mutableIntStateOf(vpnPrefs.getInt("ping_timeout_seconds", 5).coerceIn(2, 15)) }
            Text("УМНЫЕ ЦЕЛИ ПИНГА", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
            Text("Одна цель на строку: название|HTTPS-адрес. Эти варианты появятся при долгом нажатии на «Пинг».", color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
            OutlinedTextField(
                value = pingEndpointsConfig,
                onValueChange = { pingEndpointsConfig = it; vpnPrefs.edit().putString("ping_endpoints", it).apply() },
                modifier = Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 10.dp),
                minLines = 3,
                maxLines = 6,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = White),
                label = { Text("Цели проверки") },
                placeholder = { Text("Telegram|https://telegram.org/") },
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = White, unfocusedTextColor = White, focusedBorderColor = Accent, unfocusedBorderColor = Surface2, cursorColor = Accent)
            )
            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Тайм-аут проверки", color = White, modifier = Modifier.weight(1f), fontSize = 12.sp)
                    Text("${pingTimeout} сек", color = White, fontSize = 11.sp)
                }
                Slider(value = pingTimeout.toFloat(), onValueChange = { pingTimeout = it.toInt().coerceIn(2, 15); vpnPrefs.edit().putInt("ping_timeout_seconds", pingTimeout).apply() }, valueRange = 2f..15f, steps = 12)
                Text("Время ожидания ответа от каждого узла. Короткий тайм-аут ускоряет проверку, но может ошибочно помечать медленные серверы.", color = Muted, fontSize = 10.sp)
            }
            HorizontalDivider(color = Surface2)
            var pingBatch by remember { mutableIntStateOf(vpnPrefs.getInt("ping_batch_size", 5).coerceIn(1, 20)) }
            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Параллельных проверок", color = White, modifier = Modifier.weight(1f), fontSize = 12.sp); Text(pingBatch.toString(), color = White, fontSize = 11.sp) }
                Slider(value = pingBatch.toFloat(), onValueChange = { pingBatch = it.toInt().coerceIn(1, 20); vpnPrefs.edit().putInt("ping_batch_size", pingBatch).apply() }, valueRange = 1f..20f, steps = 18)
                Text("Больше одновременных проверок ускоряет Ping All, но увеличивает нагрузку на устройство и сеть.", color = Muted, fontSize = 10.sp)
            }
            HorizontalDivider(color = Surface2)
            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Тип проверки", color = White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                SegmentedChoice(
                    options = listOf("http" to "HTTP", "icmp" to "ICMP"),
                    selected = pingType,
                    onSelect = { pingType = it; vpnPrefs.edit().putString("ping_type", it).apply() }
                )
                if (pingType == "http") {
                    Text("Источник проверки", color = White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    SegmentedChoice(options = listOf("custom" to "Свой URL", "subscription" to "Из подписки"), selected = pingSource,
                        onSelect = { pingSource = it; vpnPrefs.edit().putString("ping_source", it).apply() })
                    Text("HTTP-метод", color = White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    SegmentedChoice(options = listOf("HEAD" to "HEAD", "GET" to "GET"), selected = pingHttpMethod,
                        onSelect = { pingHttpMethod = it; vpnPrefs.edit().putString("ping_http_method", it).apply() })
                    if (pingSource == "subscription") {
                        val selectedEngine = vpnPrefs.getString("selected_profile_engine", null)
                        val configText = runCatching { org.json.JSONObject(selectedEngine ?: "{}").toString(2) }.getOrDefault("В конфигурации подписки нет JSON.")
                        Text("Конфигурация проверки из выбранной подписки", color = Muted, fontSize = 10.sp)
                        Text(configText, color = Muted, fontSize = 9.sp, lineHeight = 12.sp, maxLines = 8, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().background(Surface2.copy(alpha = .45f), RoundedCornerShape(8.dp)).padding(8.dp))
                    }
                    OutlinedTextField(
                        value = pingTarget,
                        onValueChange = { pingTarget = it; vpnPrefs.edit().putString("ping_target", it).apply() },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = pingSource == "custom",
                        singleLine = true,
                        label = { Text("Цель HTTP-проверки") },
                        supportingText = { Text("Полный URL, например https://cp.cloudflare.com/") }
                    )
                } else {
                    Text("ICMP использует системную проверку доступности адреса сервера. Некоторые сети и Android-устройства блокируют ICMP; в таком случае используйте HTTP.", color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
                }
            }
        }
        }
        Spacer(Modifier.height(18.dp))
        if (settingsTab == 1) {
        SettingsSection("DNS") {
            Text("Источник DNS для Xray. Изменения применяются при следующем подключении.", color = Muted, fontSize = 10.sp)
            SegmentedChoice(
                options = listOf("subscription" to "Из подписки", "cloudflare" to "Cloudflare", "google" to "Google", "custom" to "Свой"),
                selected = dnsMode,
                onSelect = { dnsMode = it; vpnPrefs.edit().putString("dns_mode", it).apply() }
            )
            if (dnsMode == "subscription") {
                val selectedEngine = vpnPrefs.getString("selected_profile_engine", null)
                val dnsJson = runCatching { org.json.JSONObject(selectedEngine ?: "{}").optJSONObject("dns")?.toString(2) ?: "В выбранной конфигурации DNS явно не задан." }.getOrDefault("Не удалось прочитать DNS из конфигурации.")
                Text("DNS из конфигурации подписки", color = Muted, fontSize = 10.sp)
                Text(dnsJson, color = Muted, fontSize = 9.sp, lineHeight = 12.sp, maxLines = 10, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().background(Surface2.copy(alpha = .45f), RoundedCornerShape(8.dp)).padding(8.dp))
            } else if (dnsMode == "custom") {
                OutlinedTextField(value = dnsCustom, onValueChange = { dnsCustom = it; vpnPrefs.edit().putString("dns_custom", it).apply() },
                    label = { Text("DNS-серверы") }, supportingText = { Text("Несколько адресов через запятую") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            } else {
                Text(if (dnsMode == "cloudflare") "1.1.1.1, 1.0.0.1" else "8.8.8.8, 8.8.4.4", color = White, fontSize = 11.sp)
            }
        }
        }
        if (settingsTab == 1) {
        SettingsSection("РЕЖИМ ТУННЕЛЯ") {
            var tunnelMode by remember { mutableStateOf(vpnPrefs.getString("tunnel_mode", "dual") ?: "dual") }
            Text("Выбор семейств IP-маршрутов. Применяется при следующем подключении.", color = Muted, fontSize = 10.sp)
            Spacer(Modifier.height(8.dp))
            SegmentedChoice(options = listOf("dual" to "IPv4 + IPv6", "ipv4" to "Только IPv4", "ipv6" to "Только IPv6"), selected = tunnelMode, onSelect = { tunnelMode = it; vpnPrefs.edit().putString("tunnel_mode", it).apply() })
            var tunnelMtu by remember { mutableIntStateOf(vpnPrefs.getInt("tunnel_mtu", 1500).coerceIn(1280, 9000)) }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) { Text("MTU", color = White, fontSize = 12.sp, modifier = Modifier.weight(1f)); Text(tunnelMtu.toString(), color = White, fontSize = 11.sp) }
            Slider(value = tunnelMtu.toFloat(), onValueChange = { tunnelMtu = it.toInt().coerceIn(1280, 9000); vpnPrefs.edit().putInt("tunnel_mtu", tunnelMtu).apply() }, valueRange = 1280f..9000f, steps = 370)
        }
        }
        Spacer(Modifier.height(18.dp))
        if (settingsTab == 2) {
        SettingsSection("ФРАГМЕНТАЦИЯ И ШУМЫ") {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("TCP fragmentation", color = White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text("Разделение первых TCP-пакетов / TLS ClientHello", color = Muted, fontSize = 10.sp)
                }
                Switch(tcpFragmentEnabled, onCheckedChange = { tcpFragmentEnabled = it; vpnPrefs.edit().putBoolean("tcp_fragment_enabled", it).apply() })
            }
            if (tcpFragmentEnabled) {
                SegmentedChoice(options = listOf("tlshello" to "TLS Hello", "1-3" to "Первые 1–3"), selected = fragmentPackets, onSelect = { fragmentPackets = it; vpnPrefs.edit().putString("tcp_fragment_packets", it).apply() })
                OutlinedTextField(value = fragmentLengths, onValueChange = { fragmentLengths = it; vpnPrefs.edit().putString("tcp_fragment_lengths", it).apply() }, label = { Text("Размеры фрагментов, байты") }, supportingText = { Text("Например: 3-5,6-8,10-20") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = fragmentDelays, onValueChange = { fragmentDelays = it; vpnPrefs.edit().putString("tcp_fragment_delays", it).apply() }, label = { Text("Задержка между фрагментами, мс") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            HorizontalDivider(color = Surface2)
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("UDP noise", color = White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text("Дополнительные шумовые UDP-пакеты перед данными", color = Muted, fontSize = 10.sp)
                }
                Switch(udpNoiseEnabled, onCheckedChange = { udpNoiseEnabled = it; vpnPrefs.edit().putBoolean("udp_noise_enabled", it).apply() })
            }
            if (udpNoiseEnabled) {
                OutlinedTextField(value = noiseBytes, onValueChange = { noiseBytes = it; vpnPrefs.edit().putString("udp_noise_bytes", it).apply() }, label = { Text("Размер шума, байты") }, supportingText = { Text("Например: 8-32") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = noiseReset, onValueChange = { noiseReset = it; vpnPrefs.edit().putString("udp_noise_reset", it).apply() }, label = { Text("Сброс, секунды") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = noiseDelay, onValueChange = { noiseDelay = it; vpnPrefs.edit().putString("udp_noise_delay", it).apply() }, label = { Text("Задержка, мс") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            Text("Применяется к поддерживаемым Xray TCP/UDP outbound. Не все протоколы используют оба вида маскировки. Изменения действуют после переподключения.", color = Muted, fontSize = 10.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 8.dp))
        }
        }
        Spacer(Modifier.height(18.dp))
        if (settingsTab == 2) {
        SettingsSection("МАРШРУТИЗАЦИЯ ПО ПРИЛОЖЕНИЯМ") {
            Text("Сейчас Android-туннель Helium использует один активный профиль для всех приложений, попавших в VPN. Разные профили для Telegram, браузера и других приложений требуют отдельного UID-aware TUN-движка; текущий Xray TUN этого не предоставляет.", color = Muted, fontSize = 10.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 8.dp))
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text("Какие приложения идут через VPN", color = White, fontWeight = FontWeight.Medium)
                Text(
                    when (routingMode) {
                        "include" -> "Через VPN идут только выбранные приложения"
                        "exclude" -> "Выбранные приложения обходят VPN"
                        else -> "Весь трафик устройства идёт через VPN"
                    },
                    color = Muted, fontSize = 11.sp
                )
                Spacer(Modifier.height(10.dp))
                SegmentedChoice(
                    options = listOf("all" to "Все", "include" to "Только выбранные", "exclude" to "Все, кроме выбранных"),
                    selected = routingMode,
                    onSelect = { mode -> routingMode = mode; vpnPrefs.edit().putString("routing_mode", mode).apply() }
                )
            }
            if (routingMode != "all") {
                HorizontalDivider(color = Surface2)
                SettingsAction(
                    "Выбранные приложения",
                    if (routingApps.isEmpty()) "Пока не выбрано ни одного" else "Выбрано: ${routingApps.size}",
                    "Выбрать"
                ) { showAppPicker = true }
                routingApps.forEach { packageName ->
                    val appLabel = remember(packageName) {
                        runCatching { context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(packageName, 0)).toString() }.getOrDefault(packageName)
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp)).background(Surface2.copy(alpha = .55f)).padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(appLabel, color = White, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("×", color = Muted, fontSize = 20.sp, modifier = Modifier.clickable {
                            routingApps = routingApps - packageName
                            vpnPrefs.edit().putStringSet("routing_apps", HashSet(routingApps)).apply()
                        }.padding(horizontal = 7.dp))
                    }
                }
                if (routingApps.isEmpty()) {
                    Text(
                        "Пока список пуст, через VPN пойдут все приложения.",
                        color = Muted, fontSize = 10.sp, modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
            }
            if (vpnActive) {
                Text("Изменения применятся при следующем подключении.", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(vertical = 8.dp))
            }
        }
        }
        Spacer(Modifier.height(18.dp))
        if (settingsTab == 2) {
        SettingsSection("ПАРАМЕТРЫ ПОДКЛЮЧЕНИЯ") {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("MUX", color = White, fontWeight = FontWeight.Medium)
                    Text("Объединять несколько потоков в одно соединение", color = Muted, fontSize = 11.sp)
                }
                Switch(
                    checked = muxEnabled,
                    onCheckedChange = {
                        muxEnabled = it
                        vpnPrefs.edit().putBoolean("mux_enabled", it).apply()
                    }
                )
            }
            if (muxEnabled) {
                HorizontalDivider(color = Surface2)
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Concurrency", color = White, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Text(muxConcurrency.toString(), color = Accent, fontWeight = FontWeight.SemiBold)
                    }
                    Slider(
                        value = muxConcurrency.toFloat(),
                        onValueChange = { value ->
                            muxConcurrency = value.toInt().coerceIn(1, 128)
                            vpnPrefs.edit().putInt("mux_concurrency", muxConcurrency).apply()
                        },
                        valueRange = 1f..128f,
                        steps = 126
                    )
                    Text("Количество одновременных TCP-потоков на одном соединении.", color = Muted, fontSize = 10.sp)
                }
                HorizontalDivider(color = Surface2)
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("XUDP concurrency", color = White, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Text(xudpConcurrency.toString(), color = Accent, fontWeight = FontWeight.SemiBold)
                    }
                    Slider(
                        value = xudpConcurrency.toFloat(),
                        onValueChange = { value ->
                            xudpConcurrency = value.toInt().coerceIn(1, 128)
                            vpnPrefs.edit().putInt("xudp_concurrency", xudpConcurrency).apply()
                        },
                        valueRange = 1f..128f,
                        steps = 126
                    )
                    Text("Лимит параллельных XUDP-потоков.", color = Muted, fontSize = 10.sp)
                }
                HorizontalDivider(color = Surface2)
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Text("UDP через прокси на порту 443", color = White, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    SegmentedChoice(
                        options = listOf("reject" to "Отклонять", "allow" to "Разрешать", "skip" to "Пропускать"),
                        selected = muxUdp443,
                        onSelect = {
                            muxUdp443 = it
                            vpnPrefs.edit().putString("mux_udp443", it).apply()
                        }
                    )
                    Text("Для совместимости с QUIC / HTTP/3 обычно выбирайте «Разрешать». Отклонение UDP/443 может мешать отдельным сайтам и приложениям.", color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
                }
            }
            HorizontalDivider(color = Surface2)
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("TCP Fast Open", color = White, fontWeight = FontWeight.Medium)
                    Text("Сокращает задержку установления TCP-соединения, если поддерживается сетью.", color = Muted, fontSize = 10.sp)
                }
                Switch(
                    checked = tcpFastOpen,
                    onCheckedChange = {
                        tcpFastOpen = it
                        vpnPrefs.edit().putBoolean("tcp_fast_open", it).apply()
                    }
                )
            }
            Text(
                "Настройки применяются при следующем подключении. MUX может помочь при множестве коротких запросов, но ухудшить скорость больших загрузок и тестов.",
                color = Muted, fontSize = 10.sp, lineHeight = 14.sp,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
        }
        if (settingsTab == 2 && vpnActive) {
            Text("Параметры MUX изменятся после переподключения.", color = Muted, fontSize = 10.sp,
                modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(18.dp))
        if (settingsTab == 3) {
        SettingsSection("VPN И БЕЗОПАСНОСТЬ") {
            SettingsAction("Системные настройки VPN", "Всегда включённый VPN и блокировка без VPN", "Открыть") {
                runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            SettingsAction("Разрешения уведомлений", "Статус подключения и управление из уведомления", "Настроить") {
                val intent = if (Build.VERSION.SDK_INT >= 26) Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                    else Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${context.packageName}"))
                runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            SettingsAction("Информация о приложении", "Разрешения, батарея и фоновые ограничения", "Открыть") {
                runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        }
        }
        Spacer(Modifier.height(18.dp))
        if (settingsTab == 3) {
        SettingsSection("ПОДПИСКИ") {
            SettingsRow("Подключено подписок", subscriptionCount.toString())
            SettingsRow("Метаданные", "Трафик, срок действия, баннеры, объявления, ссылки и интервал обновления")
            SettingsRow("Обновление", "Вручную из вкладки Профили")
        }
        }
        Spacer(Modifier.height(18.dp))
        if (settingsTab == 3) {
        SettingsSection("ОБНОВЛЕНИЯ") {
            Text(updateMessage, color = Muted, fontSize = 11.sp, lineHeight = 15.sp,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            if (updateBusy && updateProgress > 0) {
                LinearProgressIndicator(
                    progress = { updateProgress / 100f },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    color = Accent,
                    trackColor = Surface2
                )
                Text("Загрузка APK: $updateProgress%", color = Muted, fontSize = 10.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        updateScope.launch {
                            updateBusy = true
                            updateMessage = "Проверяем GitHub Releases…"
                            try {
                                val result = AppUpdater.check(context)
                                latestRelease = result.release
                                releaseHistory = AppUpdater.listReleases()
                                selectedRelease = result.release
                                updateAvailable = result.isUpdateAvailable
                                updateMessage = when {
                                    result.release == null -> "В релизах GitHub пока нет APK-файла."
                                    result.isUpdateAvailable -> "Доступна версия ${result.release.tagName}. Можно скачать и установить её прямо отсюда."
                                    else -> "Установлена актуальная версия ${result.installedVersion}."
                                }
                            } catch (error: Exception) {
                                updateMessage = "Не удалось проверить обновления: ${error.message ?: error.javaClass.simpleName}"
                            } finally {
                                updateBusy = false
                            }
                        }
                    },
                    enabled = !updateBusy,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Text(if (updateBusy) "ПРОВЕРКА…" else "ПРОВЕРИТЬ", fontSize = 10.sp)
                }
                if ((updateAvailable && latestRelease != null) || selectedRelease != null) {
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
                                val intent = Intent(
                                    android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    android.net.Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                                updateMessage = "Разрешите установку неизвестных приложений для Helium, затем нажмите «Скачать и установить» ещё раз."
                            } else {
                                updateScope.launch {
                                    updateBusy = true
                                    updateProgress = 0
                                    try {
                                        val targetRelease = selectedRelease ?: latestRelease!!
                                        val updatePrefs = context.getSharedPreferences("helium_updates", Context.MODE_PRIVATE)
                                        val previousId = updatePrefs.getLong("download_id", 0L)
                                        val previousTag = updatePrefs.getString("download_tag", null)
                                        val previousStatus = if (previousTag == targetRelease.tagName) AppUpdater.queryPersistent(context, previousId) else null
                                        val downloadId = if (previousStatus != null &&
                                            (previousStatus.status == android.app.DownloadManager.STATUS_RUNNING ||
                                             previousStatus.status == android.app.DownloadManager.STATUS_PENDING ||
                                             previousStatus.status == android.app.DownloadManager.STATUS_PAUSED ||
                                             previousStatus.status == android.app.DownloadManager.STATUS_SUCCESSFUL)) {
                                            previousId
                                        } else {
                                            AppUpdater.enqueuePersistent(context, targetRelease)
                                        }
                                        updateMessage = "Загрузка выполняется системной службой Android. Её можно продолжить после закрытия Helium."
                                        var finished = false
                                        while (!finished) {
                                            val state = AppUpdater.queryPersistent(context, downloadId)
                                                ?: throw IllegalStateException("Системная загрузка не найдена")
                                            updateProgress = state.progress
                                            when (state.status) {
                                                android.app.DownloadManager.STATUS_SUCCESSFUL -> {
                                                    val apk = AppUpdater.verifiedDownloadedApk(context, targetRelease)
                                                    AppUpdater.install(context, apk)
                                                    updateMessage = "APK загружен и проверен. Открываем системный установщик…"
                                                    finished = true
                                                }
                                                android.app.DownloadManager.STATUS_FAILED ->
                                                    throw IllegalStateException("Загрузка прервана системой (код ${state.reason}). Нажмите повторить.")
                                                else -> {
                                                    updateMessage = "Загрузка APK: ${state.progress}%. Она продолжится и после закрытия приложения."
                                                    kotlinx.coroutines.delay(900)
                                                }
                                            }
                                        }
                                    } catch (error: Exception) {
                                        updateMessage = "Не удалось установить обновление: ${error.message ?: error.javaClass.simpleName}"
                                    } finally {
                                        updateBusy = false
                                    }
                                }
                            }
                        },
                        enabled = !updateBusy,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Text(if (updateBusy) "ЗАГРУЗКА…" else "СКАЧАТЬ И УСТАНОВИТЬ", fontSize = 9.sp)
                    }
                }
            }
            if (releaseHistory.isNotEmpty()) {
                Text("ВЕРСИИ GITHUB RELEASES", color = Muted, fontSize = 9.sp, modifier = Modifier.padding(top = 12.dp))
                releaseHistory.forEach { release ->
                    val isSelected = selectedRelease?.tagName == release.tagName
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) Accent.copy(alpha = .14f) else Surface2.copy(alpha = .35f))
                        .clickable { selectedRelease = release }
                        .padding(horizontal = 11.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(release.tagName, color = White, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        if (release.tagName == latestRelease?.tagName) Text("ПОСЛЕДНЯЯ", color = Accent, fontSize = 8.sp)
                        else Text("ВЫБРАТЬ", color = Muted, fontSize = 8.sp)
                    }
                }
                Text("Можно выбрать любую опубликованную сборку. Android может запретить установку более старой версии поверх новой; для отката иногда потребуется удалить текущую версию, что может удалить локальные данные.", color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
            }
            Text("Источник: GitHub Releases · APK проверяется по SHA-256 перед запуском установщика.",
                color = Muted, fontSize = 9.sp, modifier = Modifier.padding(top = 8.dp))
            latestRelease?.pageUrl?.takeIf { it.isNotBlank() }?.let { releaseUrl ->
                TextButton(onClick = { openExternalUrl(context, releaseUrl) }) {
                    Text("Открыть страницу релиза", color = Muted, fontSize = 10.sp)
                }
            }
        }
        }
        Spacer(Modifier.height(18.dp))
        if (settingsTab == 3) {
        SettingsSection("ПУБЛИЧНЫЙ IP") {
            var ipService by remember { mutableStateOf(vpnPrefs.getString("public_ip_service", "https://api.ipify.org") ?: "https://api.ipify.org") }
            var ipJsonPath by remember { mutableStateOf(vpnPrefs.getString("public_ip_json_path", "ip") ?: "ip") }
            Text("HTTPS-сервис может возвращать IP обычным текстом или JSON. Запрос выполняется через VPN-сеть.", color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
            OutlinedTextField(value = ipService, onValueChange = { ipService = it; vpnPrefs.edit().putString("public_ip_service", it).apply() }, label = { Text("URL сервиса") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = ipJsonPath, onValueChange = { ipJsonPath = it; vpnPrefs.edit().putString("public_ip_json_path", it).apply() }, label = { Text("JSON-путь до IP") }, supportingText = { Text("Например: ip или data.ip. Оставьте пустым для обычного текстового ответа.") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        }
        if (settingsTab == 3) {
        SettingsSection("О HELIUM") {
            SettingsRow("VPN-движок", "Xray / libXray")
            SettingsRow("Версия Xray", xrayVersionLabel)
            Text("Ядро встроено в libXray. Отдельная замена без пересборки совместимого libXray.aar небезопасна: возможна несовместимость API и потеря соединения. Обновление Xray будет поставляться вместе с проверенной сборкой Helium.", color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
            SettingsRow("Протоколы", "VLESS · VMess · Trojan · Shadowsocks · Hysteria2 · TUIC · WireGuard")
            SettingsRow("MTProto", "Прокси-режим; не системный VPN-туннель")
            SettingsRow("Версия", "Helium $versionName")
            TextButton(onClick = { openExternalUrl(context, "https://github.com/TERRUM-CLOUD/Helium") }) {
                Text("GitHub · исходный код и релизы ↗", color = White, fontSize = 11.sp)
            }
        }
        }
        Spacer(Modifier.height(24.dp))
    }
    if (showPresetFactory) {
        PresetFactoryDialog(onDismiss = { showPresetFactory = false }, onSave = { preset ->
            onSavePresets(presets.filter { it.id == "builtin-fastest" } + presets.filterNot { it.id == "builtin-fastest" } + preset)
            showPresetFactory = false
        })
    }
    if (showAppPicker) {
        AppPickerDialog(
            initial = routingApps,
            onDismiss = { showAppPicker = false },
            onSave = { chosen ->
                routingApps = chosen
                vpnPrefs.edit().putStringSet("routing_apps", HashSet(chosen)).apply()
                showAppPicker = false
            }
        )
    }
}

@Composable private fun PresetFactoryDialog(onDismiss: () -> Unit, onSave: (ConnectionPreset) -> Unit) {
    var name by remember { mutableStateOf("Мой сценарий") }
    var strategy by remember { mutableStateOf("fastest") }
    var action by remember { mutableStateOf("connect") }
    var logic by remember { mutableStateOf("all") }
    var autoSwitch by remember { mutableStateOf(false) }
    var interval by remember { mutableIntStateOf(5) }
    var improvement by remember { mutableIntStateOf(20) }
    val rules = remember { mutableStateListOf(PresetCondition("protocol", "equals", "VLESS")) }
    val fields = listOf("name", "address", "protocol", "transport", "port", "country", "security", "tls", "flow", "subscription", "raw")
    val fieldLabels = mapOf("name" to "Имя / remarks", "address" to "Адрес / host", "protocol" to "Протокол", "transport" to "Транспорт / network", "port" to "Порт", "country" to "Страна / регион", "security" to "Защита", "tls" to "TLS / Reality", "flow" to "Flow", "subscription" to "Источник / подписка", "raw" to "Полная конфигурация")
    val operators = listOf("equals", "not_equals", "contains", "not_contains", "regex", "starts_with", "ends_with")
    val operatorLabels = mapOf("equals" to "равно", "not_equals" to "не равно", "contains" to "содержит", "not_contains" to "не содержит", "regex" to "regex", "starts_with" to "начинается с", "ends_with" to "заканчивается на")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Конструктор пресета") },
        text = {
            Column(Modifier.heightIn(max = 540.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Название сценария") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("УСЛОВИЯ ОТБОРА", fontSize = 10.sp, color = Muted, fontWeight = FontWeight.Bold)
                Text("Сущность → оператор → значение. Для regex используется Java regular expression.", fontSize = 10.sp, color = Muted)
                SegmentedChoice(options = listOf("all" to "Все условия (AND)", "any" to "Любое (OR)"), selected = logic, onSelect = { logic = it })
                rules.forEachIndexed { index, rule ->
                    Column(Modifier.fillMaxWidth().background(Surface2, RoundedCornerShape(12.dp)).padding(9.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Условие ${index + 1}", color = White, fontSize = 11.sp, modifier = Modifier.weight(1f))
                            if (rules.size > 1) TextButton(onClick = { rules.removeAt(index) }) { Text("Удалить", color = Muted, fontSize = 10.sp) }
                        }
                        var fieldMenu by remember(index) { mutableStateOf(false) }
                        var opMenu by remember(index) { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick = { fieldMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(fieldLabels[rule.entity] ?: rule.entity, color = White, fontSize = 11.sp) }
                            DropdownMenu(expanded = fieldMenu, onDismissRequest = { fieldMenu = false }) {
                                fields.forEach { field -> DropdownMenuItem(text = { Text(fieldLabels[field] ?: field) }, onClick = { rules[index] = rule.copy(entity = field); fieldMenu = false }) }
                            }
                        }
                        Box {
                            OutlinedButton(onClick = { opMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(operatorLabels[rule.operator] ?: rule.operator, color = White, fontSize = 11.sp) }
                            DropdownMenu(expanded = opMenu, onDismissRequest = { opMenu = false }) {
                                operators.forEach { op -> DropdownMenuItem(text = { Text(operatorLabels[op] ?: op) }, onClick = { rules[index] = rule.copy(operator = op); opMenu = false }) }
                            }
                        }
                        OutlinedTextField(value = rule.value, onValueChange = { rules[index] = rule.copy(value = it) }, label = { Text(if (rule.operator == "regex") "Регулярное выражение" else "Значение") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
                TextButton(onClick = { rules.add(PresetCondition("name", "contains", "")) }) { Text("＋ Добавить условие", color = White) }
                HorizontalDivider(color = Surface2)
                Text("ВЫБОР ПРОФИЛЯ", fontSize = 10.sp, color = Muted, fontWeight = FontWeight.Bold)
                SegmentedChoice(options = listOf("fastest" to "Быстрый среди найденных", "selected" to "Текущий, если подходит"), selected = strategy, onSelect = { strategy = it })
                Text("ДЕЙСТВИЕ ПРИ СОВПАДЕНИИ", fontSize = 10.sp, color = Muted, fontWeight = FontWeight.Bold)
                SegmentedChoice(options = listOf("connect" to "Подключить", "select" to "Только выбрать"), selected = action, onSelect = { action = it })
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Автопереключение", color = White, fontSize = 11.sp, modifier = Modifier.weight(1f)); Switch(autoSwitch, onCheckedChange = { autoSwitch = it }) }
                if (autoSwitch) {
                    Text("Проверка каждые $interval мин · улучшение от $improvement%", color = Muted, fontSize = 10.sp)
                    Slider(value = interval.toFloat(), onValueChange = { interval = it.toInt().coerceIn(1, 30) }, valueRange = 1f..30f, steps = 28)
                    Slider(value = improvement.toFloat(), onValueChange = { improvement = it.toInt().coerceIn(5, 80) }, valueRange = 5f..80f, steps = 14)
                }
            }
        },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank() && rules.any { it.value.isNotBlank() }) onSave(ConnectionPreset(UUID.randomUUID().toString(), name.trim(), strategy, "Все", 5, autoSwitch, interval, improvement, logic, rules.toList(), action)) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable private fun SegmentedChoice(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Surface2, RoundedCornerShape(14.dp)).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEach { (key, label) ->
            val active = key == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                    .background(if (active) Surface else Color.Transparent)
                    .clickable { onSelect(key) }.padding(vertical = 9.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, color = if (active) White else Muted, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

private data class InstalledApp(val packageName: String, val label: String, val icon: androidx.compose.ui.graphics.ImageBitmap?)

private fun loadLaunchableApps(context: Context): List<InstalledApp> {
    val pm = context.packageManager
    val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val infos = if (Build.VERSION.SDK_INT >= 33) pm.queryIntentActivities(query, PackageManager.ResolveInfoFlags.of(0))
        else @Suppress("DEPRECATION") pm.queryIntentActivities(query, 0)
    return infos.mapNotNull { info ->
        val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
        if (pkg == context.packageName) return@mapNotNull null
        val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
        val icon = runCatching { info.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        InstalledApp(pkg, label, icon)
    }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
}

@Composable private fun AppPickerDialog(initial: Set<String>, onDismiss: () -> Unit, onSave: (Set<String>) -> Unit) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<InstalledApp>?>(null) }
    var selected by remember { mutableStateOf(initial) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { apps = withContext(Dispatchers.Default) { loadLaunchableApps(context) } }
    val shown = remember(apps, query) {
        apps.orEmpty().filter { query.isBlank() || it.label.contains(query.trim(), true) || it.packageName.contains(query.trim(), true) }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.fillMaxWidth().fillMaxHeight(0.88f).padding(horizontal = 16.dp),
            shape = RoundedCornerShape(24.dp), color = Surface
        ) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Text("Приложения", color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Выбрано: ${selected.size}", color = Muted, fontSize = 11.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Поиск приложений…", color = Muted, fontSize = 13.sp) },
                    singleLine = true, shape = RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.height(8.dp))
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (apps == null) {
                        CircularProgressIndicator(Modifier.align(Alignment.Center), color = Muted, strokeWidth = 2.dp)
                    } else if (shown.isEmpty()) {
                        Text("Ничего не найдено", color = Muted, fontSize = 12.sp, modifier = Modifier.align(Alignment.Center))
                    } else {
                        LazyColumn(Modifier.fillMaxSize()) {
                            items(shown, key = { it.packageName }) { app ->
                                val checked = app.packageName in selected
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        selected = if (checked) selected - app.packageName else selected + app.packageName
                                    }.padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (app.icon != null) Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(36.dp))
                                    else Spacer(Modifier.size(36.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(app.label, color = White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(app.packageName, color = Muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Checkbox(checked = checked, onCheckedChange = { isOn ->
                                        selected = if (isOn) selected + app.packageName else selected - app.packageName
                                    })
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { selected = emptySet() }, enabled = selected.isNotEmpty()) { Text("Сбросить", color = Muted) }
                    Row {
                        TextButton(onClick = onDismiss) { Text("Отмена", color = Muted) }
                        TextButton(onClick = { onSave(selected) }) { Text("Готово", color = Accent) }
                    }
                }
            }
        }
    }
}

@Composable private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, color = Muted, fontSize = 9.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
        content()
    }
}

@Composable private fun SettingsRow(title: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = White,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            modifier = Modifier.weight(0.38f)
        )
        Text(
            value,
            color = Muted,
            fontSize = 10.sp,
            modifier = Modifier.weight(0.62f),
            textAlign = TextAlign.End
        )
    }
    HorizontalDivider(color = Surface2)
}

@Composable private fun SettingsAction(title: String, subtitle: String, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = White, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            Text(subtitle, color = Muted, fontSize = 10.sp)
        }
        Text(action, color = White, fontSize = 11.sp)
    }
    HorizontalDivider(color = Surface2)
}


@Composable private fun ImportDialog(onDismiss: () -> Unit, onImport: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val context = LocalContext.current
    AlertDialog(onDismissRequest = onDismiss, containerColor = Surface,
        title = { Text("Добавить сервер или подписку", color = White) },
        text = { Column {
            Text("Вставьте ссылку на сервер или подписку, JSON либо отсканируйте QR-код.", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = text, onValueChange = { text=it }, modifier=Modifier.fillMaxWidth(),
                minLines=4, placeholder={Text("vless://… или URL подписки", color=Muted)})
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { readClipboard(context)?.let { text = it } }, modifier = Modifier.weight(1f)) {
                    Text("Вставить", color = Accent, fontSize = 11.sp)
                }
                OutlinedButton(onClick = {
                    GmsBarcodeScanning.getClient(context).startScan()
                        .addOnSuccessListener { barcode -> barcode.rawValue?.let { text = it } }
                }, modifier = Modifier.weight(1f)) { Text("Сканировать QR", color = Accent, fontSize = 11.sp) }
            }
        } },
        confirmButton = { TextButton(onClick={onImport(text)}) { Text("Добавить", color=Accent) } },
        dismissButton = { TextButton(onClick=onDismiss) { Text("Отмена", color=Muted) } })
}
@Composable private fun SubscriptionDialog(
    loading: Boolean,
    error: String?,
    initialUrl: String,
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf(initialUrl) }
    val context = LocalContext.current
    LaunchedEffect(initialUrl) { if (initialUrl.isNotBlank()) url = initialUrl }
    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        containerColor = Surface,
        title = { Text("Новая подписка", color = White) },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it },
                    label = { Text("Название (необязательно)") }, singleLine = true,
                    enabled = !loading, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = url, onValueChange = { url = it },
                    label = { Text("URL подписки") }, singleLine = true,
                    enabled = !loading, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { readClipboard(context)?.let { url = it.trim() } }, enabled = !loading,
                        modifier = Modifier.weight(1f)) { Text("Из буфера", color = Accent, fontSize = 11.sp) }
                    OutlinedButton(onClick = {
                        GmsBarcodeScanning.getClient(context).startScan()
                            .addOnSuccessListener { barcode -> barcode.rawValue?.let { url = it } }
                    }, enabled = !loading, modifier = Modifier.weight(1f)) {
                        Text("Сканировать QR", color = Accent, fontSize = 11.sp)
                    }
                }
                if (loading) {
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Accent)
                        Text("Получаем подписку и разбираем конфигурации…", color = Muted, fontSize = 12.sp)
                    }
                }
                if (!error.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(error, color = c(0xFFBDBDBD, 0xFF4F5762), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(name, url.trim()) }, enabled = url.trim().startsWith("http") && !loading) {
                if (loading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Accent)
                else Text("Загрузить", color = Accent)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !loading) { Text("Отмена", color = Muted) } }
    )
}

private fun readClipboard(context: Context): String? = runCatching {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    if (!clipboard.hasPrimaryClip()) null else clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
}.getOrNull()?.takeIf { it.isNotBlank() }

private fun downloadSubscription(address: String): SubscriptionResponse {
    val connection = (URL(address).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15000
        readTimeout = 25000
        instanceFollowRedirects = true
        requestMethod = "GET"
        setRequestProperty("User-Agent", "Helium-Android/0.8")
        setRequestProperty("Accept", "application/json, text/plain, */*")
    }
    try {
        val code = connection.responseCode
        if (code !in 200..299) throw IllegalStateException("Сервер подписки ответил HTTP $code")
        val stream = connection.inputStream
        val bytes = stream.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                if (total > 2 * 1024 * 1024) throw IllegalStateException("Ответ подписки больше 2 МБ")
                out.write(buffer, 0, n)
            }
            out.toByteArray()
        }
        val body = String(bytes, Charsets.UTF_8).trim().also {
            if (it.isBlank()) throw IllegalStateException("Сервер вернул пустую подписку")
        }
        // 3x-ui / Xray subscription metadata is commonly exposed in HTTP headers.
        val info = connection.getHeaderField("subscription-userinfo").orEmpty()
        fun infoValue(key: String): Long? = Regex("(?:^|[;\\s])${key}=(\\d+)", RegexOption.IGNORE_CASE)
            .find(info)?.groupValues?.getOrNull(1)?.toLongOrNull()
        fun decodeMetadataHeader(raw: String?): String? {
            val value = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
            val candidates = listOf(value, value.removePrefix("base64:").trim())
            for (candidate in candidates) {
                if (candidate.startsWith("http://", true) || candidate.startsWith("https://", true) ||
                    candidate.startsWith("data:image/", true)) return candidate
                val compact = candidate.replace(Regex("\\s"), "")
                val decoded = runCatching { String(Base64.decode(compact, Base64.DEFAULT), Charsets.UTF_8).trim() }
                    .recoverCatching { String(Base64.decode(compact, Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8).trim() }
                    .getOrNull()
                val explicitlyEncoded = value.startsWith("base64:", true)
                val looksBase64 = compact.length >= 16 && compact.matches(Regex("[A-Za-z0-9_+/=-]+"))
                if (!decoded.isNullOrBlank() && decoded.none { it.isISOControl() } &&
                    (explicitlyEncoded || looksBase64 || decoded.startsWith("http://", true) ||
                        decoded.startsWith("https://", true) || decoded.startsWith("data:image/", true))) return decoded
            }
            return value
        }
        fun header(vararg names: String): String? = names.firstNotNullOfOrNull { name ->
            decodeMetadataHeader(connection.getHeaderField(name))
        }
        return SubscriptionResponse(
            body = body,
            uploadBytes = infoValue("upload"),
            downloadBytes = infoValue("download"),
            totalBytes = infoValue("total"),
            expireAt = infoValue("expire"),
            webPageUrl = header("profile-web-page-url", "profile-web-page", "web-page-url"),
            supportUrl = header("support-url", "profile-support-url"),
            bannerUrl = decodeBannerHeader(connection.getHeaderField("profile-banner")
                ?: connection.getHeaderField("profile-banner-url") ?: connection.getHeaderField("subscription-banner")
                ?: connection.getHeaderField("subscription-banner-url") ?: connection.getHeaderField("banner-url"), address),
            announcement = header("profile-announcement", "subscription-announcement", "announce", "announcement"),
            profileTitle = header("profile-title", "subscription-title", "profile-name", "subscription-name", "x-profile-title"),
            updateInterval = header("profile-update-interval", "update-interval")?.toLongOrNull(),
            botUrl = header("profile-bot-url", "profile-telegram-url", "bot-url", "telegram-url"),
            contactEmail = header("profile-email", "support-email", "contact-email", "email")
        )
    } finally { connection.disconnect() }
}

private fun decodeBannerHeader(raw: String?, subscriptionUrl: String): String? {
    val value = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
    if (value.startsWith("http://", true) || value.startsWith("https://", true) || value.startsWith("data:image/", true)) return value
    val encoded = value.substringAfter("base64,", value.removePrefix("base64:")).replace(Regex("\\s"), "")
    val bytes = runCatching { Base64.decode(encoded, Base64.DEFAULT) }
        .recoverCatching { Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP) }.getOrNull()
    if (bytes != null && bytes.size > 8) {
        val mime = when {
            bytes.size >= 8 && bytes.sliceArray(0..7).contentEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) -> "image/png"
            bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte() -> "image/jpeg"
            bytes.size >= 6 && String(bytes, 0, 6, Charsets.US_ASCII).startsWith("GIF8") -> "image/gif"
            bytes.size >= 12 && String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" && String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP" -> "image/webp"
            else -> null
        }
        if (mime != null) return "data:$mime;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
    return runCatching { URL(URL(subscriptionUrl), value).toString() }.getOrDefault(value)
}

private fun createQrBitmap(value: String): android.graphics.Bitmap? = runCatching {
    val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(value, com.google.zxing.BarcodeFormat.QR_CODE, 640, 640)
    android.graphics.Bitmap.createBitmap(640, 640, android.graphics.Bitmap.Config.ARGB_8888).also { bitmap ->
        for (x in 0 until 640) for (y in 0 until 640) bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
    }
}.getOrNull()

private fun formatBytes(value: Long): String {
    if (value < 0L) return "—"
    val units = listOf("Б", "КБ", "МБ", "ГБ", "ТБ")
    var amount = value.toDouble()
    var index = 0
    while (amount >= 1024.0 && index < units.lastIndex) { amount /= 1024.0; index++ }
    return String.format(java.util.Locale.getDefault(), if (index == 0) "%.0f %s" else "%.2f %s", amount, units[index])
}

private fun formatExpiry(epochSeconds: Long): String {
    return runCatching {
        java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault())
            .format(java.util.Date(epochSeconds * 1000L))
    }.getOrDefault("—")
}

private fun openExternalUrl(context: Context, value: String) {
    runCatching {
        val uri = android.net.Uri.parse(value)
        val intent = Intent(Intent.ACTION_VIEW, uri)
        context.startActivity(intent)
    }
}

private fun subscriptionFormatHint(url: String, payload: String): String {
    val path = runCatching { URL(url).path.lowercase() }.getOrDefault("")
    return when {
        payload.contains("<html", true) -> "3x-ui вернула HTML-страницу вместо подписки. Проверьте URL и используйте адрес сервера подписок."
        path.contains("/sub/") && !path.contains("/json/") -> "Похоже, это стандартная 3x-ui подписка /sub/. Для JSON-формата нужен отдельный JSON URL из настроек подписки 3x-ui (обычно /json/ или настроенный subJsonPath)."
        payload.startsWith("{") || payload.startsWith("[") -> "JSON получен, но структура не распознана как Xray/3x-ui. Нужен пример ответа без UUID, ключей и доменов."
        else -> "Не удалось найти поддерживаемые конфигурации. Проверьте, что ссылка ведёт на endpoint подписки 3x-ui, а не на веб-панель."
    }
}

private fun parsePayload(payload: String, sourceId: String?, subscription: Boolean): List<Profile> {
    val trimmed = payload.trim().removePrefix("\uFEFF")
    val decodedCandidates = linkedSetOf(trimmed)
    // 3x-ui standard subscriptions are commonly Base64-encoded URI lists.
    if (!trimmed.startsWith("{") && !trimmed.startsWith("[") && !trimmed.startsWith("<")) {
        val compact = trimmed.replace(Regex("\\s"), "")
        runCatching { String(Base64.decode(compact, Base64.DEFAULT), Charsets.UTF_8).trim() }
            .getOrNull()?.takeIf { it.isNotBlank() }?.let(decodedCandidates::add)
        runCatching { String(Base64.decode(compact, Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8).trim() }
            .getOrNull()?.takeIf { it.isNotBlank() }?.let(decodedCandidates::add)
    }

    for (candidate in decodedCandidates) {
        val jsonProfiles = parseXrayJson(candidate, sourceId, subscription)
        // Do not collapse profiles by host/name: one 3x-ui node can have
        // multiple independent inbounds with different ports, transports,
        // TLS/Reality, UUIDs and flow settings. Only byte-identical payloads
        // are safe to treat as duplicates.
        if (jsonProfiles.isNotEmpty()) return jsonProfiles.distinctBy { it.engineConfig ?: it.raw }
        val uriProfiles = parseUriList(candidate, sourceId, subscription)
        if (uriProfiles.isNotEmpty()) return uriProfiles.distinctBy { it.raw }
    }
    return emptyList()
}

private fun parseUriList(text: String, sourceId: String?, subscription: Boolean): List<Profile> =
    text.lines().mapNotNull { rawLine ->
        val line = rawLine.trim().removePrefix("\uFEFF")
        if (line.isBlank() || line.startsWith("#") || !line.contains("://")) return@mapNotNull null
        val scheme = line.substringBefore("://").lowercase()
        val protocol = when (scheme) {
            "vless" -> "VLESS"; "vmess" -> "VMess"; "trojan" -> "Trojan"
            "ss" -> "Shadowsocks"; "hy2", "hysteria2" -> "Hysteria2"
            "tuic" -> "TUIC"; "wireguard" -> "WireGuard"; "mtproto" -> "MTProto"
            "socks", "socks5" -> "SOCKS"; "http", "https" -> "HTTP"
            else -> return@mapNotNull null
        }
        val uri = runCatching { java.net.URI(line) }.getOrNull()
        val host = uri?.host ?: line.substringAfter("@").substringBefore(":").takeIf { it.isNotBlank() }
        val fragment = runCatching { java.net.URLDecoder.decode(uri?.rawFragment ?: "", "UTF-8") }.getOrNull()
        Profile(name = fragment?.takeIf { it.isNotBlank() } ?: host ?: "$protocol profile",
            address = host ?: protocol, protocol = protocol, raw = line,
            sourceId = sourceId, isSubscription = subscription)
    }

/** Parses the Xray JSON emitted by the 3x-ui JSON subscription endpoint. */
private fun parseXrayJson(text: String, sourceId: String?, subscription: Boolean): List<Profile> {
    val root = runCatching {
        when (text.trim().firstOrNull()) {
            '{' -> org.json.JSONObject(text)
            '[' -> org.json.JSONArray(text)
            else -> null
        }
    }.getOrNull() ?: return emptyList()
    val result = mutableListOf<Profile>()
    val supported = setOf("vless", "vmess", "trojan", "shadowsocks", "socks", "http", "wireguard", "freedom", "blackhole", "dns")

    fun cleanRemarks(value: String?): String? = value
        ?.replace(Regex("[\\p{Cc}&&[^\\n\\t]]"), "")
        ?.trim()
        ?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }

    fun profileFrom(outbound: org.json.JSONObject, owner: org.json.JSONObject?, inheritedRemarks: String?) {
        val protocolRaw = outbound.optString("protocol").lowercase()
        if (protocolRaw !in supported) return
        val protocol = when (protocolRaw) {
            "vless" -> "VLESS"; "vmess" -> "VMess"; "trojan" -> "Trojan"
            "shadowsocks" -> "Shadowsocks"; "socks" -> "SOCKS"; "http" -> "HTTP"
            "wireguard" -> "WireGuard"; "freedom" -> "Direct"; "blackhole" -> "Block"; "dns" -> "DNS"
            else -> return
        }
        if (protocol in setOf("Direct", "Block", "DNS")) return
        val settings = outbound.optJSONObject("settings") ?: org.json.JSONObject()
        val host = findAddress(settings) ?: findAddress(outbound) ?: "Неизвестный адрес"
        val tag = outbound.optString("tag").takeIf { it.isNotBlank() }
        val name = cleanRemarks(owner?.opt("remarks") as? String)
            ?: cleanRemarks(inheritedRemarks)
            ?: cleanRemarks(outbound.opt("remarks") as? String)
            ?: tag
            ?: "$protocol · $host"

        // Keep the full parent Xray document (routing, DNS, policy and other settings),
        // but isolate this profile's outbound and retain auxiliary direct/block outbounds.
        val engineConfig = runCatching {
            val config = if (owner != null) org.json.JSONObject(owner.toString()) else org.json.JSONObject()
            val original = owner?.optJSONArray("outbounds") ?: org.json.JSONArray().put(outbound)
            val selected = org.json.JSONArray().put(outbound)
            for (i in 0 until original.length()) {
                val candidate = original.optJSONObject(i) ?: continue
                if (candidate === outbound) continue
                val p = candidate.optString("protocol").lowercase()
                if (p in setOf("freedom", "blackhole", "dns", "loopback")) selected.put(candidate)
            }
            if (selected.length() == 1) selected.put(org.json.JSONObject().put("protocol", "freedom").put("tag", "direct"))
            config.put("outbounds", selected)
            config.remove("inbounds") // replaced by the app-owned TUN inbound at connect time
            config.toString()
        }.getOrNull()
        result += Profile(
            name = name, address = host, protocol = protocol, raw = outbound.toString(),
            sourceId = sourceId, isSubscription = subscription, engineConfig = engineConfig
        )
    }

    fun walk(value: Any?, inheritedRemarks: String? = null) {
        when (value) {
            is org.json.JSONObject -> {
                val remarks = cleanRemarks(value.opt("remarks") as? String) ?: inheritedRemarks
                val outbounds = value.optJSONArray("outbounds")
                if (outbounds != null) {
                    for (i in 0 until outbounds.length()) {
                        val outbound = outbounds.optJSONObject(i) ?: continue
                        profileFrom(outbound, value, remarks)
                    }
                    val keys = value.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (key != "outbounds") walk(value.opt(key), remarks)
                    }
                } else if (value.has("protocol") && value.has("settings")) {
                    profileFrom(value, null, remarks)
                } else {
                    val keys = value.keys()
                    while (keys.hasNext()) walk(value.opt(keys.next()), remarks)
                }
            }
            is org.json.JSONArray -> for (i in 0 until value.length()) walk(value.opt(i), inheritedRemarks)
        }
    }
    walk(root)
    return result.distinctBy { it.engineConfig ?: it.raw }
}


private fun remarksFromXrayConfig(raw: String): String? = runCatching {
    val root = org.json.JSONObject(raw)
    root.opt("remarks") as? String
}.getOrNull()?.replace(Regex("[\\p{Cc}&&[^\\n\\t]]"), "")?.trim()
    ?.takeIf { it.isNotBlank() && !it.equals("null", true) }

private fun findAddress(value: org.json.JSONObject): String? {
    val keys = listOf("vnext", "servers", "endpoints", "peers")
    for (key in keys) {
        val array = value.optJSONArray(key) ?: continue
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val address = item.optString("address").takeIf { it.isNotBlank() }
                ?: item.optString("host").takeIf { it.isNotBlank() }
            if (address != null) return address
        }
    }
    return value.optString("address").takeIf { it.isNotBlank() }
        ?: value.optString("server").takeIf { it.isNotBlank() }
}
