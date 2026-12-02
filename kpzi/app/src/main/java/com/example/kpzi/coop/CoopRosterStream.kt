package com.example.kpzi.coop

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import org.json.JSONObject
import java.util.concurrent.TimeUnit

internal object CoopRosterStream {
    private val client = OkHttpClient.Builder().pingInterval(10, TimeUnit.SECONDS).build()
    val keepAlive = byteArrayOf(0x4b, 0x44).toByteString()

    fun open(
        token: String,
        snapshot: (WebSocket, CoopLobby) -> Unit,
        ended: (WebSocket, Boolean?) -> Unit,
    ): WebSocket = client.newWebSocket(Request.Builder().url(CoopConfig.VOICE_WS).build(), object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            webSocket.send((byteArrayOf(0x4b, 0x43) + token.toByteArray(Charsets.US_ASCII)).toByteString())
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            if (bytes.size < 2 || bytes[0] != 0x4b.toByte()) return
            when (bytes[1].toInt() and 255) {
                0xc4 -> runCatching { CoopApi.parseLobby(JSONObject(bytes.substring(2).utf8())) }
                    .onSuccess { snapshot(webSocket, it) }
                0xc5 -> ended(webSocket, bytes.size > 2 && bytes[2] == 1.toByte())
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(code, null)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = ended(webSocket, null)
        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = ended(webSocket, null)
    })
}
