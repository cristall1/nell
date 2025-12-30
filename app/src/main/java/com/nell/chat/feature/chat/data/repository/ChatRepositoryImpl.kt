package com.nell.chat.feature.chat.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.nell.chat.core.network.ApiService
import com.nell.chat.core.network.SocketManager
import com.nell.chat.core.network.dto.SendMessageRequest
import com.nell.chat.core.util.Resource
import com.nell.chat.feature.chat.domain.model.Chat
import com.nell.chat.feature.chat.domain.model.ChatUser
import com.nell.chat.feature.chat.domain.model.LastMessage
import com.nell.chat.feature.chat.domain.model.Message
import com.nell.chat.feature.chat.domain.model.MessageStatus
import com.nell.chat.feature.chat.domain.model.MessageType
import com.nell.chat.feature.chat.domain.repository.ChatRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.asRequestBody
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepositoryImpl @Inject constructor(
    private val apiService: ApiService,
    private val dataStore: DataStore<Preferences>,
    private val socketManager: SocketManager,
    @ApplicationContext private val context: Context
) : ChatRepository {

    companion object {
        private const val TAG = "ChatRepository"
        private const val BASE_URL = "http://91.200.13.114:3000"
    }
    
    /**
     * Convert relative URL to absolute URL
     * /uploads/file.jpg -> http://91.200.13.114:3000/uploads/file.jpg
     */
    private fun toAbsoluteUrl(url: String?): String {
        if (url.isNullOrEmpty()) return ""
        return if (url.startsWith("/")) {
            "$BASE_URL$url"
        } else if (url.startsWith("http")) {
            url
        } else {
            "$BASE_URL/$url"
        }
    }

    private val userIdKey = stringPreferencesKey("user_id")
    private val tokenKey = stringPreferencesKey("auth_token")

    private suspend fun getCurrentUserId(): String? {
        return dataStore.data.map { it[userIdKey] }.first()
    }

    private suspend fun getToken(): String? {
        return dataStore.data.map { it[tokenKey] }.first()
    }

    suspend fun connectSocket() {
        val token = getToken()
        if (token != null) {
            socketManager.connect(token)
        }
    }

    override fun getChats(): Flow<List<Chat>> = flow {
        connectSocket()

        while (true) {
            try {
                val currentUserId = getCurrentUserId()
                val chatsDto = apiService.getChats()
                val chats = chatsDto.map { dto ->
                    Chat(
                        chatId = dto.id,
                        participants = listOf(currentUserId ?: "", dto.otherUser?.id ?: ""),
                        otherUser = dto.otherUser?.let { user ->
                            ChatUser(
                                userId = user.id,
                                username = user.username,
                                displayName = user.displayName ?: user.username,
                                avatarUrl = user.avatarUrl ?: "",
                                isOnline = user.isOnline,
                                lastSeen = parseTimestamp(user.lastSeen)
                            )
                        },
                        lastMessage = dto.lastMessage?.let { msg ->
                            LastMessage(
                                text = msg.text ?: "",
                                senderId = msg.senderId,
                                timestamp = parseTimestamp(msg.createdAt),
                                type = parseMessageType(msg.mediaType)
                            )
                        },
                        unreadCount = mapOf((currentUserId ?: "") to dto.unreadCount),
                        createdAt = parseTimestamp(dto.createdAt)
                    )
                }
                emit(chats)
            } catch (e: Exception) {
                Log.e(TAG, "Error loading chats", e)
                emit(emptyList())
            }
            delay(5000)
        }
    }

    override fun getMessages(chatId: String): Flow<List<Message>> = flow {
        val currentUserId = getCurrentUserId()

        // Join chat room
        socketManager.joinChat(chatId)

        // Poll for messages
        while (true) {
            try {
                val messagesDto = apiService.getMessages(chatId)
                val messages = messagesDto.map { dto ->
                    Message(
                        messageId = dto.id,
                        chatId = dto.chatId,
                        senderId = dto.senderId,
                        text = dto.text ?: "",
                        mediaUrl = toAbsoluteUrl(dto.mediaUrl),
                        mediaType = parseMessageType(dto.mediaType),
                        timestamp = parseTimestamp(dto.createdAt),
                        status = parseMessageStatus(dto.status),
                        isOwn = dto.senderId == currentUserId
                    )
                }
                emit(messages)
            } catch (e: Exception) {
                Log.e(TAG, "Error loading messages", e)
            }
            delay(1500) // Poll every 1.5 seconds
        }
    }

    override suspend fun getOrCreateChat(otherUserId: String): Resource<Chat> {
        return try {
            val currentUserId = getCurrentUserId() ?: return Resource.Error("Не авторизован")

            val response = apiService.createChat(mapOf("userId" to otherUserId))
            val chatId = response["id"] as? String ?: return Resource.Error("Ошибка создания чата")

            val chatDto = apiService.getChat(chatId)

            val chat = Chat(
                chatId = chatDto.id,
                participants = listOf(currentUserId, otherUserId),
                otherUser = chatDto.otherUser?.let { user ->
                    ChatUser(
                        userId = user.id,
                        username = user.username,
                        displayName = user.displayName ?: user.username,
                        avatarUrl = user.avatarUrl ?: "",
                        isOnline = user.isOnline
                    )
                },
                createdAt = parseTimestamp(chatDto.createdAt)
            )

            Resource.Success(chat)
        } catch (e: Exception) {
            Log.e(TAG, "Error creating chat", e)
            Resource.Error(e.message ?: "Ошибка создания чата")
        }
    }

    /**
     * Send message with optional client-generated ID
     * The server will use this ID if provided, enabling proper deduplication
     * 
     * NOTE: We only use HTTP for sending to avoid duplicates.
     * Socket.IO is used for real-time receiving only.
     */
    override suspend fun sendMessage(chatId: String, text: String, clientMessageId: String?): Resource<Message> {
        return try {
            val currentUserId = getCurrentUserId() ?: return Resource.Error("Не авторизован")

            // Use client ID or generate new one
            val messageId = clientMessageId ?: UUID.randomUUID().toString()
            Log.d(TAG, "Sending message to $chatId with ID: $messageId")

            // Send via HTTP only (Socket.IO broadcasting is handled by server)
            val response = apiService.sendMessage(
                chatId,
                SendMessageRequest(text = text, clientId = messageId)
            )

            Log.d(TAG, "Message confirmed by server: ${response.id}")

            val message = Message(
                messageId = response.id,
                chatId = response.chatId,
                senderId = response.senderId,
                text = response.text ?: "",
                mediaType = parseMessageType(response.mediaType),
                timestamp = parseTimestamp(response.createdAt),
                status = MessageStatus.SENT,
                isOwn = true
            )

            Resource.Success(message)
        } catch (e: Exception) {
            Log.e(TAG, "Error sending message", e)
            Resource.Error(e.message ?: "Ошибка отправки")
        }
    }

    override suspend fun sendMediaMessage(chatId: String, mediaUri: Uri, isVideo: Boolean): Resource<Message> {
        return try {
            val currentUserId = getCurrentUserId() ?: return Resource.Error("Не авторизован")
            
            // Get file from Uri
            val contentResolver = context.contentResolver
            val mimeType = contentResolver.getType(mediaUri) ?: if (isVideo) "video/mp4" else "audio/mp4"
            
            // Create temp file
            val inputStream = contentResolver.openInputStream(mediaUri)
                ?: return Resource.Error("Не удалось открыть файл")
            
            // Get file name from URI or use extension from mimeType
            val fileName = mediaUri.lastPathSegment ?: "file"
            val extension = when {
                mimeType.startsWith("audio/") -> ".m4a"
                mimeType.startsWith("video/") -> ".mp4"
                mimeType.contains("jpeg") || mimeType.contains("jpg") -> ".jpg"
                mimeType.contains("png") -> ".png"
                mimeType.contains("gif") -> ".gif"
                mimeType.contains("webp") -> ".webp"
                mimeType.startsWith("image/") -> ".jpg"
                mimeType.contains("pdf") -> ".pdf"
                mimeType.contains("word") || mimeType.contains("document") -> ".docx"
                mimeType.contains("excel") || mimeType.contains("spreadsheet") -> ".xlsx"
                fileName.contains(".") -> "." + fileName.substringAfterLast(".")
                else -> ""
            }
            val tempFile = java.io.File.createTempFile("upload_", extension, context.cacheDir)
            tempFile.outputStream().use { output ->
                inputStream.copyTo(output)
            }
            inputStream.close()
            
            // Create multipart body
            val requestBody = tempFile.asRequestBody(mimeType.toMediaTypeOrNull())
            val filePart = okhttp3.MultipartBody.Part.createFormData("file", tempFile.name, requestBody)
            
            // Upload file
            Log.d(TAG, "Uploading media to chat $chatId, type: $mimeType")
            val uploadResponse = apiService.uploadMedia(chatId, filePart)
            Log.d(TAG, "Upload success: ${uploadResponse.mediaUrl}")
            
            // Delete temp file
            tempFile.delete()
            
            // Send message with media
            val messageType = when {
                mimeType.startsWith("audio/") -> "audio"
                mimeType.startsWith("video/") -> "video"
                mimeType.startsWith("image/") -> "image"
                else -> "file"
            }
            
            val response = apiService.sendMessage(
                chatId,
                SendMessageRequest(
                    text = "",
                    mediaUrl = uploadResponse.mediaUrl,
                    mediaType = messageType
                )
            )
            
            Log.d(TAG, "Media message sent: ${response.id}")
            
            val message = Message(
                messageId = response.id,
                chatId = response.chatId,
                senderId = response.senderId,
                text = response.text ?: "",
                mediaUrl = toAbsoluteUrl(response.mediaUrl),
                mediaType = parseMessageType(response.mediaType),
                timestamp = parseTimestamp(response.createdAt),
                status = MessageStatus.SENT,
                isOwn = true
            )
            
            Resource.Success(message)
        } catch (e: Exception) {
            Log.e(TAG, "Error sending media message", e)
            Resource.Error(e.message ?: "Ошибка отправки медиа")
        }
    }

    override suspend fun markMessagesAsRead(chatId: String) {
        // Server marks as read when fetching
    }

    override suspend fun updateMessageStatus(messageId: String, chatId: String, status: String) {
        // Not implemented
    }

    fun sendTyping(chatId: String, isTyping: Boolean) {
        socketManager.sendTyping(chatId, isTyping)
    }

    fun observeTyping(): Flow<Map<String, String>> {
        return socketManager.typingUsers
    }

    private fun parseTimestamp(dateString: String?): Long {
        if (dateString == null) return System.currentTimeMillis()
        return try {
            val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            format.timeZone = TimeZone.getTimeZone("UTC")
            format.parse(dateString)?.time ?: System.currentTimeMillis()
        } catch (e: Exception) {
            try {
                val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
                format.timeZone = TimeZone.getTimeZone("UTC")
                format.parse(dateString)?.time ?: System.currentTimeMillis()
            } catch (e: Exception) {
                System.currentTimeMillis()
            }
        }
    }

    private fun parseMessageType(type: String?): MessageType {
        return when (type?.lowercase()) {
            "image" -> MessageType.IMAGE
            "video" -> MessageType.VIDEO
            "audio" -> MessageType.AUDIO
            "file" -> MessageType.FILE
            else -> MessageType.TEXT
        }
    }

    private fun parseMessageStatus(status: String?): MessageStatus {
        return when (status?.lowercase()) {
            "delivered" -> MessageStatus.DELIVERED
            "read" -> MessageStatus.READ
            else -> MessageStatus.SENT
        }
    }
}
