package com.nell.chat.feature.chat.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.nell.chat.feature.chat.domain.model.Message
import com.nell.chat.feature.chat.domain.model.MessageStatus
import com.nell.chat.feature.chat.domain.model.MessageType

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey
    val messageId: String,
    val chatId: String,
    val senderId: String,
    val text: String,
    val mediaUrl: String,
    val mediaType: String,
    val timestamp: Long,
    val status: String,
    val isOwn: Boolean,
    val localMediaPath: String
) {
    fun toMessage(): Message {
        return Message(
            messageId = messageId,
            chatId = chatId,
            senderId = senderId,
            text = text,
            mediaUrl = mediaUrl,
            mediaType = MessageType.valueOf(mediaType),
            timestamp = timestamp,
            status = MessageStatus.valueOf(status),
            isOwn = isOwn,
            localMediaPath = localMediaPath
        )
    }
    
    companion object {
        fun fromMessage(message: Message): MessageEntity {
            return MessageEntity(
                messageId = message.messageId,
                chatId = message.chatId,
                senderId = message.senderId,
                text = message.text,
                mediaUrl = message.mediaUrl,
                mediaType = message.mediaType.name,
                timestamp = message.timestamp,
                status = message.status.name,
                isOwn = message.isOwn,
                localMediaPath = message.localMediaPath
            )
        }
    }
}
