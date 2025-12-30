package com.nell.chat.feature.chat.domain.model

data class Chat(
    val chatId: String = "",
    val participants: List<String> = emptyList(),
    val lastMessage: LastMessage? = null,
    val unreadCount: Map<String, Int> = emptyMap(),
    val createdAt: Long = System.currentTimeMillis(),
    // Local fields (not stored in Firestore)
    val otherUser: ChatUser? = null
)

data class LastMessage(
    val text: String = "",
    val senderId: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val type: MessageType = MessageType.TEXT
)

data class ChatUser(
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    val isOnline: Boolean = false,
    val lastSeen: Long = 0
)

enum class MessageType {
    TEXT, IMAGE, VIDEO, AUDIO, FILE
}
