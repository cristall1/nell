package com.nell.chat.feature.chat.presentation.conversation

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nell.chat.core.util.Resource
import com.nell.chat.feature.chat.domain.model.Chat
import com.nell.chat.feature.chat.domain.model.Message
import com.nell.chat.feature.chat.domain.model.MessageStatus
import com.nell.chat.feature.chat.domain.model.MessageType
import com.nell.chat.feature.chat.domain.repository.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ConversationViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val dataStore: DataStore<Preferences>,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    companion object {
        private const val TAG = "ConversationViewModel"
        private val USER_ID_KEY = stringPreferencesKey("user_id")
    }

    private val chatId: String = savedStateHandle.get<String>("chatId") ?: ""

    // Cached user ID
    private var currentUserId: String? = null

    // Messages with deduplication
    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages.asStateFlow()

    // Chat info
    private val _chat = MutableStateFlow<Chat?>(null)
    val chat: StateFlow<Chat?> = _chat.asStateFlow()

    // Sending state - prevents double clicks
    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    // Events for UI
    private val _events = MutableSharedFlow<ConversationEvent>()
    val events = _events.asSharedFlow()

    // Local pending messages map (clientId -> Message)
    private val pendingMessages = mutableMapOf<String, Message>()

    private var messagesJob: Job? = null

    init {
        if (chatId.isNotEmpty()) {
            loadCurrentUserId()
            loadMessages()
            loadChat()
        }
    }

    private fun loadCurrentUserId() {
        viewModelScope.launch {
            currentUserId = dataStore.data.map { it[USER_ID_KEY] }.first()
            Log.d(TAG, "Current user ID: $currentUserId")
        }
    }

    private fun loadMessages() {
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            chatRepository.getMessages(chatId).collect { serverMessages ->
                // Merge server messages with pending messages and deduplicate
                val merged = mergeMessages(serverMessages, pendingMessages.values.toList())
                _messages.value = merged
            }
        }
    }

    private fun mergeMessages(serverMessages: List<Message>, pendingList: List<Message>): List<Message> {
        val allMessages = mutableMapOf<String, Message>()

        // Add server messages first
        serverMessages.forEach { msg ->
            allMessages[msg.messageId] = msg

            // If this message was pending, remove from pending and update status
            if (pendingMessages.containsKey(msg.messageId)) {
                pendingMessages.remove(msg.messageId)
                Log.d(TAG, "Message confirmed by server: ${msg.messageId}")
            }
        }

        // Add remaining pending messages (not yet confirmed by server)
        pendingList.forEach { pending ->
            if (!allMessages.containsKey(pending.messageId)) {
                allMessages[pending.messageId] = pending
            }
        }

        // Sort by timestamp ascending (oldest first)
        return allMessages.values
            .distinctBy { it.messageId }
            .sortedBy { it.timestamp }
    }

    private fun loadChat() {
        viewModelScope.launch {
            chatRepository.getChats().collect { chats ->
                _chat.value = chats.find { it.chatId == chatId }
            }
        }
    }

    /**
     * Send message with optimistic update
     * 1. Generate client-side UUID
     * 2. Create local message with SENDING status
     * 3. Add to UI immediately (optimistic)
     * 4. Send to server with same ID
     * 5. Server confirms -> update status to SENT
     */
    fun sendMessage(text: String) {
        val trimmedText = text.trim()
        if (trimmedText.isBlank()) return

        // Prevent double clicks
        if (_isSending.value) {
            Log.d(TAG, "Already sending, ignoring")
            return
        }

        viewModelScope.launch {
            _isSending.value = true

            // Get current user ID
            val userId = currentUserId ?: dataStore.data.map { it[USER_ID_KEY] }.first() ?: ""

            // 1. Generate client-side UUID
            val clientMessageId = UUID.randomUUID().toString()
            Log.d(TAG, "Sending message with clientId: $clientMessageId")

            // 2. Create optimistic message with correct userId and unique timestamp
            val optimisticMessage = Message(
                messageId = clientMessageId,
                chatId = chatId,
                senderId = userId, // Use actual user ID
                text = trimmedText,
                mediaType = MessageType.TEXT,
                timestamp = System.currentTimeMillis() + 1, // +1ms to ensure it's after previous
                status = MessageStatus.SENDING,
                isOwn = true
            )

            // 3. Add to pending and update UI immediately
            pendingMessages[clientMessageId] = optimisticMessage
            _messages.update { currentMessages ->
                (currentMessages + optimisticMessage)
                    .distinctBy { it.messageId }
                    .sortedBy { it.timestamp }
            }

            // 4. Notify UI that message was created (for clearing input)
            _events.emit(ConversationEvent.MessageSent)

            // 5. Send to server with the same ID
            when (val result = chatRepository.sendMessage(chatId, trimmedText, clientMessageId)) {
                is Resource.Success -> {
                    Log.d(TAG, "Message sent successfully: ${result.data?.messageId}")

                    // Update the pending message status to SENT
                    result.data?.let { serverMessage ->
                        pendingMessages.remove(clientMessageId)
                        _messages.update { currentMessages ->
                            currentMessages.map { msg ->
                                if (msg.messageId == clientMessageId) {
                                    msg.copy(
                                        status = MessageStatus.SENT,
                                        senderId = serverMessage.senderId,
                                        timestamp = serverMessage.timestamp // Use server timestamp
                                    )
                                } else msg
                            }.sortedBy { it.timestamp }
                        }
                    }
                }
                is Resource.Error -> {
                    Log.e(TAG, "Failed to send message: ${result.message}")
                    // Mark message as failed
                    _messages.update { currentMessages ->
                        currentMessages.map { msg ->
                            if (msg.messageId == clientMessageId) {
                                msg.copy(status = MessageStatus.SENDING) // Keep as sending or add FAILED status
                            } else msg
                        }
                    }
                    _events.emit(ConversationEvent.Error(result.message ?: "Ошибка отправки"))
                }
                is Resource.Loading -> {}
            }

            _isSending.value = false
        }
    }

    /**
     * Send voice message
     */
    fun sendVoiceMessage(audioFile: java.io.File, duration: Long) {
        viewModelScope.launch {
            _isSending.value = true
            
            val clientMessageId = UUID.randomUUID().toString()
            Log.d(TAG, "Sending voice message with clientId: $clientMessageId, duration: ${duration}ms")

            // Get current user ID
            val userId = currentUserId ?: dataStore.data.map { it[USER_ID_KEY] }.first() ?: ""

            // Create optimistic message
            val optimisticMessage = Message(
                messageId = clientMessageId,
                chatId = chatId,
                senderId = userId,
                text = "",
                mediaType = MessageType.AUDIO,
                mediaUrl = audioFile.absolutePath,
                timestamp = System.currentTimeMillis() + 1,
                status = MessageStatus.SENDING,
                isOwn = true,
                audioDuration = duration
            )

            // Add to pending and update UI immediately
            pendingMessages[clientMessageId] = optimisticMessage
            _messages.update { currentMessages ->
                (currentMessages + optimisticMessage)
                    .distinctBy { it.messageId }
                    .sortedBy { it.timestamp }
            }

            _events.emit(ConversationEvent.MessageSent)

            // Send to server
            val uri = android.net.Uri.fromFile(audioFile)
            when (val result = chatRepository.sendMediaMessage(chatId, uri, isVideo = false)) {
                is Resource.Success -> {
                    Log.d(TAG, "Voice message sent successfully")
                    result.data?.let { serverMessage ->
                        pendingMessages.remove(clientMessageId)
                        _messages.update { currentMessages ->
                            currentMessages.map { msg ->
                                if (msg.messageId == clientMessageId) {
                                    msg.copy(
                                        messageId = serverMessage.messageId,
                                        status = MessageStatus.SENT,
                                        mediaUrl = serverMessage.mediaUrl,
                                        timestamp = serverMessage.timestamp
                                    )
                                } else msg
                            }.sortedBy { it.timestamp }
                        }
                    }
                }
                is Resource.Error -> {
                    Log.e(TAG, "Failed to send voice message: ${result.message}")
                    _events.emit(ConversationEvent.Error(result.message ?: "Ошибка отправки"))
                }
                is Resource.Loading -> {}
            }

            _isSending.value = false
        }
    }

    /**
     * Send media message (image, video, file)
     */
    fun sendMediaMessage(uri: android.net.Uri, mediaType: MessageType) {
        viewModelScope.launch {
            _isSending.value = true
            
            val clientMessageId = UUID.randomUUID().toString()
            Log.d(TAG, "Sending media message with clientId: $clientMessageId, type: $mediaType")

            // Get current user ID
            val userId = currentUserId ?: dataStore.data.map { it[USER_ID_KEY] }.first() ?: ""

            // Create optimistic message
            val optimisticMessage = Message(
                messageId = clientMessageId,
                chatId = chatId,
                senderId = userId,
                text = "",
                mediaType = mediaType,
                mediaUrl = uri.toString(),
                timestamp = System.currentTimeMillis() + 1,
                status = MessageStatus.SENDING,
                isOwn = true
            )

            // Add to pending and update UI immediately
            pendingMessages[clientMessageId] = optimisticMessage
            _messages.update { currentMessages ->
                (currentMessages + optimisticMessage)
                    .distinctBy { it.messageId }
                    .sortedBy { it.timestamp }
            }

            _events.emit(ConversationEvent.MessageSent)

            // Determine if video based on type
            val isVideo = mediaType == MessageType.VIDEO
            
            // Send to server
            when (val result = chatRepository.sendMediaMessage(chatId, uri, isVideo)) {
                is Resource.Success -> {
                    Log.d(TAG, "Media message sent successfully")
                    result.data?.let { serverMessage ->
                        pendingMessages.remove(clientMessageId)
                        _messages.update { currentMessages ->
                            currentMessages.map { msg ->
                                if (msg.messageId == clientMessageId) {
                                    msg.copy(
                                        messageId = serverMessage.messageId,
                                        status = MessageStatus.SENT,
                                        mediaUrl = serverMessage.mediaUrl,
                                        timestamp = serverMessage.timestamp
                                    )
                                } else msg
                            }.sortedBy { it.timestamp }
                        }
                    }
                }
                is Resource.Error -> {
                    Log.e(TAG, "Failed to send media message: ${result.message}")
                    _events.emit(ConversationEvent.Error(result.message ?: "Ошибка отправки"))
                }
                is Resource.Loading -> {}
            }

            _isSending.value = false
        }
    }

    /**
     * Send video circle message (Telegram-style round video)
     */
    fun sendVideoCircleMessage(videoFile: java.io.File, duration: Long) {
        viewModelScope.launch {
            _isSending.value = true
            
            val clientMessageId = UUID.randomUUID().toString()
            Log.d(TAG, "Sending video circle with clientId: $clientMessageId, duration: ${duration}ms")

            // Get current user ID
            val userId = currentUserId ?: dataStore.data.map { it[USER_ID_KEY] }.first() ?: ""

            // Create optimistic message
            val optimisticMessage = Message(
                messageId = clientMessageId,
                chatId = chatId,
                senderId = userId,
                text = "",
                mediaType = MessageType.VIDEO,
                mediaUrl = videoFile.absolutePath,
                timestamp = System.currentTimeMillis() + 1,
                status = MessageStatus.SENDING,
                isOwn = true,
                videoDuration = duration
            )

            // Add to pending and update UI immediately
            pendingMessages[clientMessageId] = optimisticMessage
            _messages.update { currentMessages ->
                (currentMessages + optimisticMessage)
                    .distinctBy { it.messageId }
                    .sortedBy { it.timestamp }
            }

            _events.emit(ConversationEvent.MessageSent)

            // Send to server
            val uri = android.net.Uri.fromFile(videoFile)
            when (val result = chatRepository.sendMediaMessage(chatId, uri, isVideo = true)) {
                is Resource.Success -> {
                    Log.d(TAG, "Video circle sent successfully")
                    result.data?.let { serverMessage ->
                        pendingMessages.remove(clientMessageId)
                        _messages.update { currentMessages ->
                            currentMessages.map { msg ->
                                if (msg.messageId == clientMessageId) {
                                    msg.copy(
                                        messageId = serverMessage.messageId,
                                        status = MessageStatus.SENT,
                                        mediaUrl = serverMessage.mediaUrl,
                                        timestamp = serverMessage.timestamp
                                    )
                                } else msg
                            }.sortedBy { it.timestamp }
                        }
                    }
                }
                is Resource.Error -> {
                    Log.e(TAG, "Failed to send video circle: ${result.message}")
                    _events.emit(ConversationEvent.Error(result.message ?: "Ошибка отправки"))
                }
                is Resource.Loading -> {}
            }

            _isSending.value = false
        }
    }

    fun markAsRead() {
        viewModelScope.launch {
            chatRepository.markMessagesAsRead(chatId)
        }
    }

    override fun onCleared() {
        super.onCleared()
        messagesJob?.cancel()
    }
}

sealed class ConversationEvent {
    data object MessageSent : ConversationEvent()
    data class Error(val message: String) : ConversationEvent()
}

