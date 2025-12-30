package com.nell.chat.core.network

import android.util.Log
import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class SocketMessage(
    val id: String,
    val chatId: String,
    val senderId: String,
    val text: String?,
    val mediaUrl: String?,
    val mediaType: String,
    val status: String,
    val createdAt: String
)

data class AppUpdateNotification(
    val versionCode: Int,
    val versionName: String,
    val releaseNotes: String,
    val isForceUpdate: Boolean
)

@Singleton
class SocketManager @Inject constructor() {
    
    companion object {
        private const val TAG = "SocketManager"
        private const val SERVER_URL = "http://91.200.13.114:3000"
    }
    
    private var socket: Socket? = null
    private var currentToken: String? = null
    
    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()
    
    private val _typingUsers = MutableStateFlow<Map<String, String>>(emptyMap()) // chatId -> userId
    val typingUsers: StateFlow<Map<String, String>> = _typingUsers.asStateFlow()
    
    // App update notifications
    private val _updateNotification = MutableSharedFlow<AppUpdateNotification>(extraBufferCapacity = 1)
    val updateNotification: SharedFlow<AppUpdateNotification> = _updateNotification.asSharedFlow()
    
    fun connect(token: String) {
        if (socket?.connected() == true && currentToken == token) {
            Log.d(TAG, "Already connected")
            return
        }
        
        disconnect()
        currentToken = token
        
        try {
            val options = IO.Options().apply {
                auth = mapOf("token" to token)
                reconnection = true
                reconnectionAttempts = 10
                reconnectionDelay = 1000
                timeout = 10000
                transports = arrayOf("websocket")
                upgrade = false
            }
            
            socket = IO.socket(SERVER_URL, options).apply {
                on(Socket.EVENT_CONNECT) {
                    Log.d(TAG, "Socket connected")
                    _isConnected.value = true
                }
                
                on(Socket.EVENT_DISCONNECT) {
                    Log.d(TAG, "Socket disconnected")
                    _isConnected.value = false
                }
                
                on(Socket.EVENT_CONNECT_ERROR) { args ->
                    Log.e(TAG, "Connection error: ${args.firstOrNull()}")
                    _isConnected.value = false
                }
                
                on("typing") { args ->
                    val data = args.firstOrNull() as? JSONObject ?: return@on
                    val chatId = data.optString("chatId")
                    val userId = data.optString("userId")
                    val isTyping = data.optBoolean("isTyping", false)
                    
                    _typingUsers.value = if (isTyping) {
                        _typingUsers.value + (chatId to userId)
                    } else {
                        _typingUsers.value - chatId
                    }
                }
                
                // Listen for app update notifications from admin panel
                on("app_update_available") { args ->
                    val data = args.firstOrNull() as? JSONObject ?: return@on
                    Log.d(TAG, "📢 Update notification received: ${data}")
                    
                    val notification = AppUpdateNotification(
                        versionCode = data.optInt("versionCode", 0),
                        versionName = data.optString("versionName", ""),
                        releaseNotes = data.optString("releaseNotes", ""),
                        isForceUpdate = data.optBoolean("isForceUpdate", false)
                    )
                    _updateNotification.tryEmit(notification)
                }
                
                connect()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to connect", e)
        }
    }
    
    fun disconnect() {
        socket?.disconnect()
        socket?.off()
        socket = null
        _isConnected.value = false
    }
    
    fun joinChat(chatId: String) {
        socket?.emit("join_chat", chatId)
    }
    
    fun leaveChat(chatId: String) {
        socket?.emit("leave_chat", chatId)
    }
    
    fun sendTyping(chatId: String, isTyping: Boolean) {
        val data = JSONObject().apply {
            put("chatId", chatId)
            put("isTyping", isTyping)
        }
        socket?.emit("typing", data)
    }
    
    fun sendMessage(chatId: String, text: String, mediaUrl: String? = null, mediaType: String = "text") {
        val data = JSONObject().apply {
            put("chatId", chatId)
            put("text", text)
            mediaUrl?.let { put("mediaUrl", it) }
            put("mediaType", mediaType)
        }
        socket?.emit("send_message", data)
    }
    
    fun observeMessages(chatId: String): Flow<SocketMessage> = callbackFlow {
        val listener: (Array<Any>) -> Unit = { args ->
            (args.firstOrNull() as? JSONObject)?.let { data ->
                val msgChatId = data.optString("chatId")
                
                if (msgChatId == chatId) {
                    val message = SocketMessage(
                        id = data.optString("id"),
                        chatId = msgChatId,
                        senderId = data.optString("senderId"),
                        text = data.optString("text", null),
                        mediaUrl = data.optString("mediaUrl", null),
                        mediaType = data.optString("mediaType", "text"),
                        status = data.optString("status", "sent"),
                        createdAt = data.optString("createdAt")
                    )
                    trySend(message)
                }
            }
        }
        
        socket?.on("new_message", listener)
        
        awaitClose {
            socket?.off("new_message", listener)
        }
    }
    
    fun observeAllMessages(): Flow<SocketMessage> = callbackFlow {
        val listener: (Array<Any>) -> Unit = { args ->
            (args.firstOrNull() as? JSONObject)?.let { data ->
                val message = SocketMessage(
                    id = data.optString("id"),
                    chatId = data.optString("chatId"),
                    senderId = data.optString("senderId"),
                    text = data.optString("text", null),
                    mediaUrl = data.optString("mediaUrl", null),
                    mediaType = data.optString("mediaType", "text"),
                    status = data.optString("status", "sent"),
                    createdAt = data.optString("createdAt")
                )
                trySend(message)
            }
        }
        
        socket?.on("new_message", listener)
        
        awaitClose {
            socket?.off("new_message", listener)
        }
    }
}
