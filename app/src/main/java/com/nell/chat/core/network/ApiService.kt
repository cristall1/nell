package com.nell.chat.core.network

import com.nell.chat.core.network.dto.AuthResponse
import com.nell.chat.core.network.dto.ChatDto
import com.nell.chat.core.network.dto.KeyLoginRequest
import com.nell.chat.core.network.dto.MessageDto
import com.nell.chat.core.network.dto.RegisterRequest
import com.nell.chat.core.network.dto.SendMessageRequest
import com.nell.chat.core.network.dto.UserDto
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {
    
    // Auth
    @POST("api/auth/register")
    suspend fun register(@Body request: RegisterRequest): AuthResponse
    
    @POST("api/auth/key-login")
    suspend fun keyLogin(@Body request: KeyLoginRequest): AuthResponse
    
    @POST("api/auth/logout")
    suspend fun logout()
    
    @GET("api/users/check-username")
    suspend fun checkUsername(@Query("username") username: String): Map<String, Boolean>
    
    // Users
    @GET("api/users/me")
    suspend fun getCurrentUser(): UserDto
    
    @PUT("api/users/me")
    suspend fun updateProfile(@Body request: Map<String, String>): UserDto
    
    @GET("api/users/search")
    suspend fun searchUsers(@Query("q") query: String): List<UserDto>
    
    @GET("api/users/{id}")
    suspend fun getUser(@Path("id") userId: String): UserDto
    
    // Chats
    @GET("api/chats")
    suspend fun getChats(): List<ChatDto>
    
    @POST("api/chats")
    suspend fun createChat(@Body request: Map<String, String>): Map<String, Any>
    
    @GET("api/chats/{id}")
    suspend fun getChat(@Path("id") chatId: String): ChatDto
    
    @GET("api/chats/{id}/messages")
    suspend fun getMessages(
        @Path("id") chatId: String,
        @Query("limit") limit: Int = 50,
        @Query("before") before: String? = null
    ): List<MessageDto>
    
    @POST("api/chats/{id}/messages")
    suspend fun sendMessage(
        @Path("id") chatId: String,
        @Body request: SendMessageRequest
    ): MessageDto
    
    // Media upload
    @Multipart
    @POST("api/chats/{id}/upload")
    suspend fun uploadMedia(
        @Path("id") chatId: String,
        @Part file: MultipartBody.Part
    ): UploadResponse
}

data class UploadResponse(
    val mediaUrl: String,
    val mediaType: String
)

