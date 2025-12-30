package com.nell.chat.feature.chat.domain.repository

import android.net.Uri
import com.nell.chat.core.util.Resource
import com.nell.chat.feature.chat.domain.model.Chat
import com.nell.chat.feature.chat.domain.model.Message
import kotlinx.coroutines.flow.Flow

interface ChatRepository {
    
    fun getChats(): Flow<List<Chat>>
    
    fun getMessages(chatId: String): Flow<List<Message>>
    
    suspend fun getOrCreateChat(otherUserId: String): Resource<Chat>
    
    /**
     * Send message with optional client-generated ID for optimistic updates
     * @param chatId - target chat
     * @param text - message content
     * @param clientMessageId - optional client-side UUID for deduplication
     */
    suspend fun sendMessage(chatId: String, text: String, clientMessageId: String? = null): Resource<Message>
    
    suspend fun sendMediaMessage(chatId: String, mediaUri: Uri, isVideo: Boolean): Resource<Message>
    
    suspend fun markMessagesAsRead(chatId: String)
    
    suspend fun updateMessageStatus(messageId: String, chatId: String, status: String)
}
