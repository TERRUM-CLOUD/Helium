package cloud.terrum.helium

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Message
import android.os.Messenger
import org.json.JSONArray
import org.json.JSONObject

/**
 * Latency probes run in a separate process (":ping", see AndroidManifest).
 *
 * libXray refuses to run pingBatch/testXray while a managed Xray instance exists in the same
 * process, which is exactly the situation while the VPN is connected. This process never starts
 * the tunnel, so probes work at any time. The VPN builder excludes the app from the tunnel,
 * so these probes go straight out through the physical network instead of through the VPN.
 */
class HeliumPingService : Service() {
    private lateinit var worker: HandlerThread
    private lateinit var messenger: Messenger

    override fun onCreate() {
        super.onCreate()
        worker = HandlerThread("helium-ping").also { it.start() }
        messenger = Messenger(Handler(worker.looper) { message -> handle(message); true })
    }

    override fun onBind(intent: Intent?): IBinder = messenger.binder

    override fun onDestroy() {
        worker.quitSafely()
        super.onDestroy()
    }

    private fun handle(message: Message) {
        if (message.what != MSG_TEST) return
        val replyTo = message.replyTo ?: return
        val data = message.data
        val out = Bundle()
        try {
            val items = JSONArray(data.getString(KEY_ITEMS).orEmpty())
            val profiles = (0 until items.length()).map { index ->
                val item = items.getJSONObject(index)
                Profile(
                    name = "", address = "", protocol = "",
                    raw = item.getString("raw"),
                    engineConfig = item.optString("engine").takeIf { it.isNotBlank() }
                )
            }
            val results = XrayBridge.testProfiles(profiles, data.getString(KEY_ASSET_DIR).orEmpty(), data.getInt(KEY_TIMEOUT, 6))
            val json = JSONArray()
            results.forEach { result ->
                json.put(JSONObject().put("ok", result.success).put("delay", result.delayMs ?: -1L).put("error", result.error ?: ""))
            }
            out.putString(KEY_RESULTS, json.toString())
        } catch (error: Throwable) {
            out.putString(KEY_ERROR, error.message ?: error.javaClass.simpleName)
        }
        val reply = Message.obtain(null, MSG_RESULT)
        reply.data = out
        runCatching { replyTo.send(reply) }
    }

    companion object {
        const val MSG_TEST = 1
        const val MSG_RESULT = 2
        const val KEY_ITEMS = "items"
        const val KEY_ASSET_DIR = "assetDir"
        const val KEY_TIMEOUT = "timeout"
        const val KEY_RESULTS = "results"
        const val KEY_ERROR = "error"
    }
}
