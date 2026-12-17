package cloud.terrum.helium

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

/** Talks to [HeliumPingService] (separate process). Call only from the main thread (e.g. scope.launch). */
internal object PingClient {
    private const val CHUNK = 5

    /** Probes [profiles] in groups of five; [onResult] fires on the main thread as soon as each group is done. */
    suspend fun test(
        context: Context,
        profiles: List<Profile>,
        assetDir: String,
        timeoutSeconds: Int,
        onResult: (Int, XrayBridge.ProbeResult) -> Unit = { _, _ -> },
        batchSize: Int = CHUNK,
        pingType: String = "http",
        pingTarget: String = "https://cp.cloudflare.com/",
        httpMethod: String = "HEAD"
    ): List<XrayBridge.ProbeResult> {
        if (profiles.isEmpty()) return emptyList()
        val results = MutableList(profiles.size) { XrayBridge.ProbeResult(false, error = "Проверка не выполнена") }
        val session = Session(context.applicationContext)
        try {
            session.connect()
            profiles.chunked(batchSize.coerceIn(1, 20)).forEachIndexed { chunkIndex, group ->
                val replies = session.request(group, assetDir, timeoutSeconds, pingType, pingTarget, httpMethod)
                group.indices.forEach { offset ->
                    val index = chunkIndex * batchSize.coerceIn(1, 20) + offset
                    val result = replies.getOrNull(offset) ?: XrayBridge.ProbeResult(false, error = "Пустой результат проверки")
                    results[index] = result
                    onResult(index, result)
                }
            }
        } finally {
            session.close()
        }
        return results
    }

    private class Session(private val context: Context) {
        private var service: Messenger? = null
        private var connected: CompletableDeferred<Unit>? = null
        private var pending: CompletableDeferred<Bundle>? = null
        private var bound = false

        private val replyMessenger = Messenger(Handler(Looper.getMainLooper()) { message ->
            if (message.what == HeliumPingService.MSG_RESULT) pending?.complete(Bundle(message.data))
            true
        })

        private val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, binder: IBinder) {
                service = Messenger(binder)
                connected?.complete(Unit)
            }

            override fun onServiceDisconnected(name: ComponentName) {
                service = null
                val error = IllegalStateException("Процесс проверки неожиданно завершился")
                connected?.completeExceptionally(error)
                pending?.completeExceptionally(error)
            }
        }

        suspend fun connect() {
            val ready = CompletableDeferred<Unit>()
            connected = ready
            bound = context.bindService(Intent(context, HeliumPingService::class.java), connection, Context.BIND_AUTO_CREATE)
            if (!bound) throw IllegalStateException("Не удалось запустить службу проверки")
            withTimeout(15_000L) { ready.await() }
        }

        suspend fun request(group: List<Profile>, assetDir: String, timeoutSeconds: Int, pingType: String, pingTarget: String, httpMethod: String): List<XrayBridge.ProbeResult> {
            val target = service ?: throw IllegalStateException("Служба проверки недоступна")
            val answer = CompletableDeferred<Bundle>()
            pending = answer
            val items = JSONArray()
            group.forEach { items.put(JSONObject().put("raw", it.raw).put("engine", it.engineConfig ?: "").put("address", it.address)) }
            val message = Message.obtain(null, HeliumPingService.MSG_TEST)
            message.data = Bundle().apply {
                putString(HeliumPingService.KEY_ITEMS, items.toString())
                putString(HeliumPingService.KEY_ASSET_DIR, assetDir)
                putInt(HeliumPingService.KEY_TIMEOUT, timeoutSeconds)
                putString(HeliumPingService.KEY_TYPE, pingType)
                putString(HeliumPingService.KEY_TARGET, pingTarget)
                putString(HeliumPingService.KEY_METHOD, httpMethod)
            }
            message.replyTo = replyMessenger
            target.send(message)
            val reply = withTimeout(timeoutSeconds * 1000L + 30_000L) { answer.await() }
            reply.getString(HeliumPingService.KEY_ERROR)?.let { throw IllegalStateException(it) }
            val json = JSONArray(reply.getString(HeliumPingService.KEY_RESULTS).orEmpty())
            return (0 until json.length()).map { index ->
                val item = json.getJSONObject(index)
                val ok = item.optBoolean("ok")
                XrayBridge.ProbeResult(
                    ok,
                    item.optLong("delay", -1L).takeIf { ok && it >= 0L },
                    item.optString("error").takeIf { it.isNotBlank() }
                )
            }
        }

        fun close() {
            if (bound) runCatching { context.unbindService(connection) }
            bound = false
        }
    }
}
