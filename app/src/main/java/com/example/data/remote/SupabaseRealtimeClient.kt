package com.example.data.remote

import com.example.core.security.TokenStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject

class SupabaseRealtimeClient(
    private val clientProvider: SupabaseClientProvider,
    private val tokenStorage: TokenStorage,
) {
    private val scope = CoroutineScope(Dispatchers.IO)
    private var webSocket: WebSocket? = null
    private var heartbeatJob: Job? = null

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    fun connect() {
        if (!clientProvider.isConfigured || !tokenStorage.isSignedIn()) return
        disconnect()

        val wsBase = clientProvider.baseUrl.replaceFirst("https://", "wss://")
        val url = "$wsBase/realtime/v1/websocket?apikey=${clientProvider.anonKey}&vsn=1.0.0"
        val request = Request.Builder().url(url).build()

        webSocket = clientProvider.okHttpClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(ws: WebSocket, response: Response) {
                    val userId = tokenStorage.getUserId() ?: return
                    val accessToken = tokenStorage.getAccessToken() ?: return
                    val joinPayload = JSONObject().apply {
                        put("topic", "realtime:public:transactions")
                        put("event", "phx_join")
                        put("ref", "1")
                        put(
                            "payload",
                            JSONObject().apply {
                                put("user_token", accessToken)
                                put(
                                    "config",
                                    JSONObject().apply {
                                        put(
                                            "postgres_changes",
                                            org.json.JSONArray().put(
                                                JSONObject().apply {
                                                    put("event", "*")
                                                    put("schema", "public")
                                                    put("table", "transactions")
                                                    put("filter", "user_id=eq.$userId")
                                                }
                                            )
                                        )
                                    }
                                )
                            }
                        )
                    }
                    ws.send(joinPayload.toString())
                    startPhoenixHeartbeat(ws)
                }

                override fun onMessage(ws: WebSocket, text: String) {
                    if (text.contains("postgres_changes") || text.contains("INSERT") || text.contains("UPDATE")) {
                        _events.tryEmit(text)
                    }
                }

                override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                    heartbeatJob?.cancel()
                }

                override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                    heartbeatJob?.cancel()
                }
            }
        )
    }

    private fun startPhoenixHeartbeat(ws: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive) {
                delay(30_000L)
                val hb = JSONObject().apply {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", JSONObject())
                    put("ref", System.currentTimeMillis().toString())
                }
                ws.send(hb.toString())
            }
        }
    }

    fun disconnect() {
        heartbeatJob?.cancel()
        webSocket?.close(1000, "Disconnected")
        webSocket = null
    }
}
