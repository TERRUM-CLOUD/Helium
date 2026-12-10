package cloud.terrum.helium

import android.content.Context
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

/**
 * Downloads the small official Xray GeoIP Lite + GeoSite datasets on first use.
 * They are required by routing rules such as geoip:private, geoip:ru and geosite:category-ru.
 */
internal object XrayGeoData {
    private const val BASE = "https://github.com/XTLS/Xray-rules-dat/releases/latest/download/"
    private const val MIN_VALID_SIZE = 10_000L

    fun ensure(context: Context): File {
        val dir = File(context.filesDir, "xray-assets")
        if (!dir.exists() && !dir.mkdirs()) {
            throw IllegalStateException("Не удалось создать каталог геоданных Xray: ${dir.absolutePath}")
        }
        downloadIfMissing(File(dir, "geoip.dat"), BASE + "geoip-lite.dat.gz")
        downloadIfMissing(File(dir, "geosite.dat"), BASE + "geosite.dat.gz")
        return dir
    }

    private fun downloadIfMissing(target: File, url: String) {
        if (target.isFile && target.length() >= MIN_VALID_SIZE) return
        val compressed = File(target.parentFile, target.name + ".gz.tmp")
        val unpacked = File(target.parentFile, target.name + ".tmp")
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 25_000
                readTimeout = 45_000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Helium-Android")
            }
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("Загрузка геоданных Xray завершилась HTTP $code")
            BufferedInputStream(connection.inputStream).use { input ->
                FileOutputStream(compressed).use { output -> input.copyTo(output) }
            }
            GZIPInputStream(BufferedInputStream(compressed.inputStream())).use { input ->
                FileOutputStream(unpacked).use { output -> input.copyTo(output) }
            }
            if (!unpacked.isFile || unpacked.length() < MIN_VALID_SIZE) {
                throw IllegalStateException("Файл геоданных ${target.name} загружен некорректно")
            }
            if (target.exists() && !target.delete()) throw IllegalStateException("Не удалось заменить ${target.name}")
            if (!unpacked.renameTo(target)) throw IllegalStateException("Не удалось сохранить ${target.name}")
        } catch (e: Exception) {
            unpacked.delete()
            throw IllegalStateException(
                "Не удалось загрузить ${target.name} с XTLS/Xray-rules-dat. Проверьте интернет и повторите подключение. ${e.message ?: e.javaClass.simpleName}",
                e
            )
        } finally {
            compressed.delete()
            connection?.disconnect()
        }
    }
}
