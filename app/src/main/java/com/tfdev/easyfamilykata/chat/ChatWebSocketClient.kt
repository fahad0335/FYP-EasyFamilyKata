package com.tfdev.easyfamilykata.chat

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.*
import okio.ByteString
import java.util.concurrent.TimeUnit

/**
 * Lightweight WebSocket client wrapper using OkHttp. Not coupled to Compose or Android UI.
 * Delivers events via the provided listener interface on the IO dispatcher.
 */
class ChatWebSocketClient(
    private val baseUrl: String,
    private val tokenProvider: () -> String,
    private val listener: Listener
) {
    interface Listener {
        fun onOpen()
        fun onMessage(text: String)
        fun onFailure(t: Throwable)
        fun onClosed(code: Int, reason: String)
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private var webSocket: WebSocket? = null

    fun connect() {
        val token = tokenProvider()
        val url = "$baseUrl?token=$token"
        val request = Request.Builder().url(url).build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                super.onOpen(ws, response)
                CoroutineScope(Dispatchers.IO).launch { listener.onOpen() }
            }

            override fun onMessage(ws: WebSocket, text: String) {
                super.onMessage(ws, text)
                CoroutineScope(Dispatchers.IO).launch { listener.onMessage(text) }
            }

            override fun onMessage(ws: WebSocket, bytes: ByteString) {
                // Rare binary messages – forward as text
                onMessage(ws, bytes.utf8())
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                super.onFailure(ws, t, response)
                Log.e("ChatWebSocketClient", "WebSocket failure", t)
                CoroutineScope(Dispatchers.IO).launch { listener.onFailure(t) }
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                super.onClosed(ws, code, reason)
                CoroutineScope(Dispatchers.IO).launch { listener.onClosed(code, reason) }
            }
        })
    }

    fun sendMessage(contentJson: String) {
        webSocket?.let {
            it.send(contentJson)
        } ?: run {
            listener.onFailure(IllegalStateException("WebSocket not connected"))
        }
    }

    fun disconnect(code: Int = 1000, reason: String = "Client closed") {
        webSocket?.close(code, reason)
        webSocket = null
    }
}

