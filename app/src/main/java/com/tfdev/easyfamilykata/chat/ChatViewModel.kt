package com.tfdev.easyfamilykata.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * ViewModel dedicated to the chat feature. Maintains chat messages and connection state.
 * - Connects to WebSocket on init
 * - Exposes messages as StateFlow
 * - Simple send/receive API
 */
class ChatViewModel(
    private val webSocketBaseUrl: String,
    private val tokenProvider: () -> String
) : ViewModel() {

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isTyping = MutableStateFlow(false)
    val isTyping: StateFlow<Boolean> = _isTyping.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val client: ChatWebSocketClient = ChatWebSocketClient(
        webSocketBaseUrl,
        tokenProvider,
        object : ChatWebSocketClient.Listener {
            override fun onOpen() {
                _isConnected.value = true
                _error.value = null
            }

            override fun onMessage(text: String) {
                // Expecting raw text JSON with a field like { "content": "..." }
                viewModelScope.launch {
                    try {
                        val json = JSONObject(text)
                        val content = when {
                            json.has("content") -> json.getString("content")
                            json.has("message") -> json.getString("message")
                            else -> text
                        }
                        appendMessage(ChatMessage(text = content, sender = Sender.AI))
                        _isTyping.value = false
                    } catch (t: Throwable) {
                        appendMessage(ChatMessage(text = text, sender = Sender.AI))
                        _isTyping.value = false
                    }
                }
            }

            override fun onFailure(t: Throwable) {
                _error.value = t.localizedMessage ?: "WebSocket error"
                _isConnected.value = false
                _isTyping.value = false
            }

            override fun onClosed(code: Int, reason: String) {
                _isConnected.value = false
                _isTyping.value = false
            }
        }
    )

    init {
        connect()
    }

    private fun appendMessage(message: ChatMessage) {
        _messages.value = _messages.value + message
    }

    fun connect() {
        try {
            client.connect()
        } catch (t: Throwable) {
            _error.value = t.localizedMessage ?: "Failed to connect"
        }
    }

    fun sendUserMessage(text: String) {
        if (text.isBlank()) return
        val msg = ChatMessage(text = text.trim(), sender = Sender.USER)
        appendMessage(msg)
        _isTyping.value = true

        // Prepare JSON payload as required by server
        val payload = JSONObject()
        payload.put("content", text.trim())

        // Send via WebSocket
        viewModelScope.launch {
            try {
                client.sendMessage(payload.toString())
            } catch (t: Throwable) {
                _error.value = t.localizedMessage ?: "Send failed"
                _isTyping.value = false
            }
        }
    }

    fun disconnect() {
        client.disconnect()
        _isConnected.value = false
    }

    override fun onCleared() {
        super.onCleared()
        disconnect()
    }
}

