package com.nell.chat.core.network.dto

import com.google.gson.annotations.SerializedName

// Auth DTOs
data class RegisterRequest(
    val username: String,
    val email: String,
    val password: String,
    val displayName: String? = null
)

data class KeyLoginRequest(
    val key: String
)

data class AuthResponse(
    val token: String,
    val user: UserDto
)

// User DTO
data class UserDto(
    val id: String,
    val username: String,
    val email: String? = null,
    val displayName: String?,
    val avatarUrl: String?,
    val bio: String?,
    val isOnline: Boolean = false,
    val lastSeen: String? = null
)

// Chat DTOs
data class ChatDto(
    val id: String,
    val createdAt: String,
    val otherUser: UserDto?,
    val lastMessage: MessageDto?,
    val unreadCount: Int = 0
)

// Message DTOs
data class MessageDto(
    val id: String,
    val chatId: String,
    val senderId: String,
    val text: String?,
    val mediaUrl: String?,
    val mediaType: String = "text",
    val status: String = "sent",
    val createdAt: String,
    val isOwn: Boolean = false
)

data class SendMessageRequest(
    val text: String,
    val mediaUrl: String? = null,
    val mediaType: String = "text",
    val clientId: String? = null // Client-generated ID for deduplication
)
