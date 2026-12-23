package com.homing.messenger.data.remote

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Event from the Supabase Realtime messages channel. */
sealed interface RealtimeEvent {
    data class Inserted(val message: SyncMessage) : RealtimeEvent
    data class Updated(val message: SyncMessage) : RealtimeEvent
}

/**
 * WebSocket listener for the two message events Homing needs:
 *  - INSERT where recipient_phone_hash = my hash (new incoming message)
 *  - UPDATE where sender_id = my id (delivered / read status for my messages)
 *
 * RLS applies to both subscriptions through the user's access token. The socket
 * reconnects with backoff when the network drops. It sends a protocol heartbeat
 * to keep the connection alive; it does not poll the database.
 */
class SupabaseRealtime(
    baseUrl: String,
    anonKey: String,
    private val accessToken: String,
    private val phoneHash: String,
    private val userId: String,
    private val onEvent: (RealtimeEvent) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val wsUrl: String = buildString {
        val base = baseUrl.trim().trimEnd('/')
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://")
        append(base).append("/realtime/v1/websocket?apikey=").append(anonKey).append("&vsn=1.0.0")
    }
    private val topic = "realtime:homing-${phoneHash.take(12)}"
    private val ref = AtomicLong(0)
    private val closed = AtomicBoolean(false)

    @Volatile
    private var socket: WebSocket? = null

    @Volatile
    private var heartbeats: ScheduledExecutorService? = null

    private var attempts = 0

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            if (closed.get()) {
                webSocket.close(1000, "closing")
                return
            }
            attempts = 0
            sendJoin(webSocket)
            startHeartbeat(webSocket)
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            if (closed.get()) return
            val payload = runCatching { JSONObject(text) }.getOrNull() ?: return
            if (payload.optString("event") != "postgres_changes") return

            val data = payload.optJSONObject("payload")?.optJSONObject("data") ?: return
            val record = data.optJSONObject("record") ?: return
            val message = parseSyncMessage(record) ?: return

            when (data.optString("type")) {
                "INSERT" -> onEvent(RealtimeEvent.Inserted(message))
                "UPDATE" -> onEvent(RealtimeEvent.Updated(message))
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(1000, null)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            stopHeartbeat()
            reconnectLater()
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            stopHeartbeat()
            reconnectLater()
        }
    }

    fun connect() {
        if (closed.get()) return
        socket = client.newWebSocket(Request.Builder().url(wsUrl).build(), listener)
    }

    fun close() {
        if (!closed.compareAndSet(false, true)) return
        stopHeartbeat()
        socket?.close(1000, "closing")
        socket = null
        scope.cancel()
    }

    private fun sendJoin(webSocket: WebSocket) {
        val changes = JSONArray()
            .put(
                JSONObject()
                    .put("event", "INSERT")
                    .put("schema", "public")
                    .put("table", "messages")
                    .put("filter", "recipient_phone_hash=eq.$phoneHash"),
            )
            .put(
                JSONObject()
                    .put("event", "UPDATE")
                    .put("schema", "public")
                    .put("table", "messages")
                    .put("filter", "sender_id=eq.$userId"),
            )

        val config = JSONObject()
            .put("broadcast", JSONObject().put("ack", false).put("self", false))
            .put("presence", JSONObject().put("key", ""))
            .put("postgres_changes", changes)

        val payload = JSONObject()
            .put("config", config)
            .put("access_token", accessToken)

        val join = JSONObject()
            .put("topic", topic)
            .put("event", "phx_join")
            .put("payload", payload)
            .put("ref", ref.incrementAndGet().toString())

        webSocket.send(join.toString())
    }

    private fun startHeartbeat(webSocket: WebSocket) {
        stopHeartbeat()
        val executor = Executors.newSingleThreadScheduledExecutor()
        heartbeats = executor
        executor.scheduleAtFixedRate(
            {
                if (!closed.get()) {
                    val heartbeat = JSONObject()
                        .put("topic", "phoenix")
                        .put("event", "heartbeat")
                        .put("payload", JSONObject())
                        .put("ref", ref.incrementAndGet().toString())
                    webSocket.send(heartbeat.toString())
                }
            },
            25,
            25,
            TimeUnit.SECONDS,
        )
    }

    private fun stopHeartbeat() {
        heartbeats?.shutdownNow()
        heartbeats = null
    }

    private fun reconnectLater() {
        if (closed.get()) return
        attempts += 1
        val backoffMs = (1000L shl minOf(attempts, 4)).coerceAtMost(30_000L)
        scope.launch {
            delay(backoffMs)
            if (!closed.get()) connect()
        }
    }
}
