package sky.friends.app

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject

/**
 * Минимальный клиент Supabase Realtime (протокол Phoenix 1.0).
 * Подписки: anon-sig-<я> (сигналы звонков от сайта и приложения) и новые личные сообщения.
 */
class Realtime(
    private val onSignal: (JSONObject) -> Unit,
    private val onMessage: (JSONObject) -> Unit,
    private val onState: (Boolean) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var ws: WebSocket? = null
    private var ref = 0
    private var loop: Job? = null
    @Volatile private var open = false
    @Volatile private var stopped = false
    private var me = ""
    private var lastToken = ""

    private fun nextRef() = (++ref).toString()
    private fun topics() = listOf("realtime:anon-sig-$me", "realtime:app-dm-$me", "realtime:anon-lobby")
    @Volatile private var present = false

    /** «в сети» для друзей — только пока приложение открыто */
    fun presence(on: Boolean) {
        present = on
        if (!open) return
        send(JSONObject().put("topic", "realtime:anon-lobby").put("event", "presence").put("ref", nextRef())
            .put("payload", JSONObject().put("type", "presence").put("event", if (on) "track" else "untrack").put("payload", JSONObject().put("u", me))))
    }

    fun start() {
        stopped = false
        if (loop?.isActive == true) return
        loop = scope.launch {
            var backoff = 1000L
            while (isActive && !stopped) {
                if (!Net.loggedIn) { delay(5000); continue }
                try {
                    Net.canon()
                    me = Net.me
                    val tok = Net.token()
                    lastToken = tok
                    connect(tok)
                    backoff = 1000L
                    // держим соединение: пульс каждые 25 с, обновление токена
                    while (isActive && open && !stopped) {
                        delay(25_000)
                        send(JSONObject().put("topic", "phoenix").put("event", "heartbeat").put("payload", JSONObject()).put("ref", nextRef()))
                        val t = try { Net.token() } catch (e: ApiError) { if (e.code == 401) { stopped = true }; lastToken }
                        if (t != lastToken) { lastToken = t; topics().forEach { tp -> send(JSONObject().put("topic", tp).put("event", "access_token").put("payload", JSONObject().put("access_token", t)).put("ref", nextRef())) } }
                    }
                } catch (e: Exception) { Log.w("rt", "loop: ${e.message}") }
                try { ws?.cancel() } catch (_: Exception) {}
                open = false; onState(false)
                if (stopped) break
                delay(backoff); backoff = (backoff * 2).coerceAtMost(30_000)
            }
        }
    }

    fun stop() { stopped = true; try { ws?.close(1000, "bye") } catch (_: Exception) {}; loop?.cancel(); open = false }

    private fun send(o: JSONObject) { try { ws?.send(o.toString()) } catch (_: Exception) {} }

    private suspend fun connect(tok: String) {
        val done = kotlinx.coroutines.CompletableDeferred<Boolean>()
        val req = Request.Builder().url("${Net.URL.replace("https", "wss")}/realtime/v1/websocket?apikey=${Net.KEY}&vsn=1.0.0").build()
        ws = Net.http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                open = true; onState(true)
                val sig = JSONObject().put("broadcast", JSONObject().put("ack", false).put("self", false))
                    .put("presence", JSONObject().put("key", "")).put("postgres_changes", JSONArray()).put("private", false)
                join("realtime:anon-sig-$me", sig, tok)
                val dm = JSONObject().put("broadcast", JSONObject().put("ack", false).put("self", false))
                    .put("presence", JSONObject().put("key", ""))
                    .put("postgres_changes", JSONArray().put(JSONObject().put("event", "INSERT").put("schema", "public").put("table", "messages").put("filter", "receiver=eq.$me")))
                    .put("private", false)
                join("realtime:app-dm-$me", dm, tok)
                val lobby = JSONObject().put("broadcast", JSONObject().put("ack", false).put("self", false))
                    .put("presence", JSONObject().put("key", me)).put("postgres_changes", JSONArray()).put("private", false)
                join("realtime:anon-lobby", lobby, tok)
                if (present) scope.launch { delay(800); presence(true) }
                done.complete(true)
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val o = JSONObject(text)
                    val p = o.optJSONObject("payload") ?: return
                    when (o.optString("event")) {
                        "broadcast" -> {
                            if (p.optString("event") == "m") {
                                val pl = p.optJSONObject("payload") ?: return
                                if (pl.optString("to") == me) onSignal(pl)
                            }
                        }
                        "postgres_changes" -> {
                            val rec = p.optJSONObject("data")?.optJSONObject("record") ?: return
                            onMessage(rec)
                        }
                        "phx_reply" -> {
                            val st = p.optString("status")
                            if (st != "ok") Log.w("rt", "reply ${o.optString("topic")}: $text")
                        }
                        "system" -> Log.i("rt", "system: $text")
                    }
                } catch (e: Exception) { Log.w("rt", "parse: ${e.message}") }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { open = false; onState(false); if (!done.isCompleted) done.complete(false) }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { open = false; onState(false); if (!done.isCompleted) done.complete(false) }
        })
        if (!done.await()) throw Exception("ws failed")
    }

    private fun join(topic: String, config: JSONObject, tok: String) {
        val r = nextRef()
        send(JSONObject().put("topic", topic).put("event", "phx_join")
            .put("payload", JSONObject().put("config", config).put("access_token", tok)).put("ref", r).put("join_ref", r))
    }
}
