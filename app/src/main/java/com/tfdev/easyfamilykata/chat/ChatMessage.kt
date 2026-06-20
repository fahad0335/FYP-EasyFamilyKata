package com.tfdev.easyfamilykata.chat

import java.util.*

/**
 * Simple chat message model used by the ChatViewModel and UI.
 * Keep this small and serializable-friendly for future persistence.
 */
data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val sender: Sender,
    val timestamp: Long = System.currentTimeMillis()
)

enum class Sender {
    USER,
    AI
}

