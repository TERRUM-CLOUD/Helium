package cloud.terrum.helium

import android.content.Context
import android.app.DownloadManager
import android.database.Cursor
import android.os.Environment
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class AppRelease(
    val tagName: String,
    val versionCode: Long,
    val downloadUrl: String,
    val sha256: String?,
    val sizeBytes: Long,
    val pageUrl: String
)

data class UpdateCheck(
    val release: AppRelease?,
    val installedVersion: String,
    val latestVersion: String?,
    val isUpdateAvailable: Boolean
)

object AppUpdater {
    private const val RELEASES_API = "https://api.github.com/repos/TERRUM-CLOUD/Helium/releases?per_page=20"
    private const val USER_AGENT = "Helium-Android-Updater"

    suspend fun check(context: Context): UpdateCheck = withContext(Dispatchers.IO) {
        val packageInfo = if (Build.VERSION.SDK_INT >= 33) {
            context.packageManager.getPackageInfo(context.packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        val installedName = packageInfo.versionName ?: "0.0.0"
        val installedCode = if (Build.VERSION.SDK_INT >= 28) packageInfo.longVersionCode else {
            @Suppress("DEPRECATION") packageInfo.versionCode.toLong()
        }

        val connection = (URL(RELEASES_API).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 20000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("GitHub вернул HTTP $code")
            val payload = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val releases = JSONArray(payload)
            var selected: AppRelease? = null
            for (i in 0 until releases.length()) {
                val release = releases.optJSONObject(i) ?: continue
                if (release.optBoolean("draft", false)) continue
                val assets = release.optJSONArray("assets") ?: continue
                val apk = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
                    .firstOrNull { it.optString("name").endsWith(".apk", true) } ?: continue
                val tag = release.optString("tag_name")
                val body = release.optString("body")
                val bodyCode = Regex("(?i)versionCode\\s*[:=]?\\s*(\\d+)")
                    .find(body)?.groupValues?.getOrNull(1)?.toLongOrNull()
                val assetUrl = apk.optString("browser_download_url")
                if (!assetUrl.startsWith("https://")) continue
                selected = AppRelease(
                    tagName = tag,
                    versionCode = bodyCode ?: installedCode,
                    downloadUrl = assetUrl,
                    sha256 = apk.optString("digest").removePrefix("sha256:").takeIf { it.matches(Regex("[a-fA-F0-9]{64}")) },
                    sizeBytes = apk.optLong("size", 0L),
                    pageUrl = release.optString("html_url")
                )
                break
            }
            val available = selected?.let { it.versionCode > installedCode || compareVersions(it.tagName, installedName) > 0 } == true
            UpdateCheck(selected, installedName, selected?.tagName, available)
        } finally {
            connection.disconnect()
        }
    }


    suspend fun listReleases(): List<AppRelease> = withContext(Dispatchers.IO) {
        val connection = (URL(RELEASES_API).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000; readTimeout = 20000; instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("GitHub вернул HTTP $code")
            val releases = JSONArray(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
            buildList {
                for (i in 0 until releases.length()) {
                    val release = releases.optJSONObject(i) ?: continue
                    if (release.optBoolean("draft", false)) continue
                    val assets = release.optJSONArray("assets") ?: continue
                    val apk = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
                        .firstOrNull { it.optString("name").endsWith(".apk", true) } ?: continue
                    val tag = release.optString("tag_name")
                    val body = release.optString("body")
                    val bodyCode = Regex("(?i)versionCode\\s*[:=]?\\s*(\\d+)").find(body)?.groupValues?.getOrNull(1)?.toLongOrNull()
                    val url = apk.optString("browser_download_url")
                    if (!url.startsWith("https://")) continue
                    add(AppRelease(tag, bodyCode ?: parseVersionCode(tag), url,
                        apk.optString("digest").removePrefix("sha256:").takeIf { it.matches(Regex("[a-fA-F0-9]{64}")) },
                        apk.optLong("size", 0L), release.optString("html_url")))
                }
            }
        } finally { connection.disconnect() }
    }

    suspend fun download(
        context: Context,
        release: AppRelease,
        onProgress: (Int) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "updates").apply { mkdirs() }
        val temporary = File(directory, "helium-update.apk.part")
        val target = File(directory, "helium-update.apk")
        val connection = (URL(release.downloadUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 60000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/octet-stream")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("Не удалось скачать APK: HTTP $code")
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: release.sizeBytes
            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastPercent = -1
            connection.inputStream.use { input ->
                temporary.outputStream().buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        digest.update(buffer, 0, count)
                        downloaded += count
                        if (total > 0) {
                            val percent = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                withContext(Dispatchers.Main) { onProgress(percent) }
                            }
                        }
                    }
                    output.flush()
                }
            }
            if (release.sizeBytes > 0 && downloaded != release.sizeBytes) {
                throw IllegalStateException("Размер APK не совпадает с релизом GitHub")
            }
            val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
            if (release.sha256 != null && !actualHash.equals(release.sha256, true)) {
                throw SecurityException("SHA-256 APK не совпадает с опубликованной контрольной суммой")
            }
            if (target.exists()) target.delete()
            if (!temporary.renameTo(target)) throw IllegalStateException("Не удалось сохранить APK")
            withContext(Dispatchers.Main) { onProgress(100) }
            target
        } catch (error: Throwable) {
            temporary.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    data class DownloadStatus(val status: Int, val progress: Int, val reason: Int = 0)

    /** Android system download service survives Activity/process death and retries interrupted transfers. */
    fun enqueuePersistent(context: Context, release: AppRelease): Long {
        val safeTag = release.tagName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val request = DownloadManager.Request(Uri.parse(release.downloadUrl)).apply {
            setTitle("Helium ${release.tagName}")
            setDescription("Загрузка обновления Helium")
            setMimeType("application/vnd.android.package-archive")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
            setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "helium-update-$safeTag.apk")
            addRequestHeader("User-Agent", USER_AGENT)
        }
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val id = manager.enqueue(request)
        context.getSharedPreferences("helium_updates", Context.MODE_PRIVATE).edit()
            .putLong("download_id", id)
            .putString("download_tag", release.tagName)
            .putString("download_sha256", release.sha256 ?: "")
            .putLong("download_size", release.sizeBytes)
            .apply()
        return id
    }

    fun queryPersistent(context: Context, id: Long): DownloadStatus? {
        if (id <= 0L) return null
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val cursor: Cursor = manager.query(DownloadManager.Query().setFilterById(id)) ?: return null
        cursor.use {
            if (!it.moveToFirst()) return null
            val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val reason = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
            val downloaded = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val progress = if (total > 0) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
            return DownloadStatus(status, progress, reason)
        }
    }

    fun verifiedDownloadedApk(context: Context, release: AppRelease): File {
        val safeTag = release.tagName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "helium-update-$safeTag.apk")
        if (!file.isFile || file.length() <= 0L) throw IllegalStateException("APK ещё не загружен")
        if (release.sizeBytes > 0 && file.length() != release.sizeBytes) throw IllegalStateException("Размер APK не совпадает с релизом")
        if (release.sha256 != null) {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) { val count = input.read(buffer); if (count < 0) break; digest.update(buffer, 0, count) }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actual.equals(release.sha256, true)) throw SecurityException("SHA-256 APK не совпадает с опубликованной контрольной суммой")
        }
        return file
    }

    fun install(context: Context, apk: File): Boolean {
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
        return true
    }

    private fun parseVersionCode(tag: String): Long {
        val match = Regex("(\\d+)\\.(\\d+)\\.(\\d+)").find(tag) ?: return 0L
        val (major, minor, patch) = match.destructured
        return major.toLong() * 1_000_000L + minor.toLong() * 1_000L + patch.toLong()
    }

    private fun compareVersions(left: String, right: String): Int {
        fun parts(value: String): Pair<List<Int>, Boolean> {
            val match = Regex("(\\d+)\\.(\\d+)\\.(\\d+)(.*)").find(value) ?: return emptyList<Int>() to false
            val nums = match.groupValues.drop(1).take(3).map { it.toIntOrNull() ?: 0 }
            val stable = match.groupValues[4].isBlank()
            return nums to stable
        }
        val (a, aStable) = parts(left.removePrefix("v"))
        val (b, bStable) = parts(right.removePrefix("v"))
        for (i in 0..2) {
            val diff = (a.getOrNull(i) ?: 0).compareTo(b.getOrNull(i) ?: 0)
            if (diff != 0) return diff
        }
        return aStable.compareTo(bStable)
    }
}
