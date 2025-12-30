package com.nell.chat.feature.auth.domain.repository

import com.nell.chat.core.util.Resource
import com.nell.chat.feature.auth.domain.model.User
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    
    val currentUser: Flow<User?>
    
    val isLoggedIn: Flow<Boolean>
    
    suspend fun loginWithKey(key: String): Resource<User>
    
    suspend fun register(username: String, password: String, displayName: String): Resource<User>
    
    suspend fun checkUsernameAvailability(username: String): Resource<Boolean>
    
    suspend fun logout()
    
    suspend fun getCurrentUserId(): String?
}
