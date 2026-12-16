package com.springrain.wintergreen.presentation.call

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

@Serializable
data class SignalMessage(
    val type: String,
    val from: String? = null,
    val to: String? = null,
    val sdp: String? = null,
    val sdpMid: String? = null,
    val sdpMLineIndex: Int? = null,
    val candidate: String? = null,
    val reason: String? = null
)

/** WebSocket 訊號通道：交換 SDP 與 ICE candidate。伺服器實作見 backend/src/signaling.js。 */
class SignalingClient(private val http: OkHttpClient) {

    enum class Status { DISCONNECTED, CONNECTING, CONNECTED, FAILED }

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    private var socket: WebSocket? = null

    val status = MutableStateFlow(Status.DISCONNECTED)
    val lastError = MutableStateFlow<String?>(null)
    private val _incoming = MutableSharedFlow<SignalMessage>(extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val incoming: SharedFlow<SignalMessage> = _incoming
    val statusFlow: StateFlow<Status> get() = status

    fun connect(baseUrl: String, room: String, peerId: String, token: String) {
        disconnect()
        val normalized = baseUrl.trim().replaceFirst("ws://", "http://").replaceFirst("wss://", "https://")
        val url = normalized.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("room", room)
            ?.addQueryParameter("peer", peerId)
            ?.addQueryParameter("token", token)
            ?.build()
        if (url == null) {
            status.value = Status.FAILED
            lastError.value = "訊號伺服器網址格式錯誤"
            return
        }
        status.value = Status.CONNECTING
        socket = http.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                status.value = Status.CONNECTED
                lastError.value = null
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching { json.decodeFromString(SignalMessage.serializer(), text) }.getOrNull()?.let { _incoming.tryEmit(it) }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                status.value = Status.DISCONNECTED
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                status.value = Status.FAILED
                lastError.value = t.message ?: "連線失敗"
            }
        })
    }

    fun send(message: SignalMessage): Boolean =
        socket?.send(json.encodeToString(SignalMessage.serializer(), message)) == true

    fun disconnect() {
        socket?.close(1000, "bye")
        socket = null
        status.value = Status.DISCONNECTED
    }
}
