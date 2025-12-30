package com.nell.chat.feature.chat.domain.model

data class Message(
    val messageId: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val text: String = "",
    val mediaUrl: String = "",
    val mediaType: MessageType = MessageType.TEXT,
    val timestamp: Long = System.currentTimeMillis(),
    val status: MessageStatus = MessageStatus.SENDING,
    // Local fields
    val isOwn: Boolean = false,
    val localMediaPath: String = "", // For pending uploads
    val audioDuration: Long = 0L, // Duration in milliseconds for voice messages
    val videoDuration: Long = 0L  // Duration in milliseconds for video messages
)

enum class MessageStatus {
    SENDING,  // Message is being sent
    SENT,     // Message sent to server
    DELIVERED,// Message delivered to recipient's device
    READ      // Message has been read
}
