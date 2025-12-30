package com.nell.chat.feature.auth.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.nell.chat.core.network.ApiService
import com.nell.chat.core.network.dto.KeyLoginRequest
import com.nell.chat.core.util.Resource
import com.nell.chat.feature.auth.domain.model.User
import com.nell.chat.feature.auth.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class AuthRepositoryImpl @Inject constructor(
    private val apiService: ApiService,
    private val dataStore: DataStore<Preferences>
) : AuthRepository {
    
    private val tokenKey = stringPreferencesKey("auth_token")
    private val userIdKey = stringPreferencesKey("user_id")
    private val usernameKey = stringPreferencesKey("username")
    private val emailKey = stringPreferencesKey("email")
    private val displayNameKey = stringPreferencesKey("display_name")
    
    override val currentUser: Flow<User?> = flow {
        try {
            val token = dataStore.data.map { it[tokenKey] }.first()
            if (token != null) {
                val response = apiService.getCurrentUser()
                emit(
                    User(
                        userId = response.id,
                        username = response.username,
                        email = response.email ?: "",
                        displayName = response.displayName ?: "",
                        avatarUrl = response.avatarUrl ?: "",
                        bio = response.bio ?: "",
                        isOnline = response.isOnline
                    )
                )
            } else {
                emit(null)
            }
        } catch (e: Exception) {
            emit(null)
        }
    }
    
    override val isLoggedIn: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[tokenKey] != null
    }
    
    override suspend fun loginWithKey(key: String): Resource<User> {
        return try {
            val response = apiService.keyLogin(KeyLoginRequest(key = key))
            
            dataStore.edit { prefs ->
                prefs[tokenKey] = response.token
                prefs[userIdKey] = response.user.id
                prefs[usernameKey] = response.user.username
                prefs[emailKey] = response.user.email ?: ""
                prefs[displayNameKey] = response.user.displayName ?: ""
            }
            
            val user = User(
                userId = response.user.id,
                username = response.user.username,
                email = response.user.email ?: "",
                displayName = response.user.displayName ?: "",
                avatarUrl = response.user.avatarUrl ?: "",
                bio = response.user.bio ?: "",
                isOnline = true
            )
            
            Resource.Success(user)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Не удалось выполнить вход")
        }
    }
    
    override suspend fun register(username: String, password: String, displayName: String): Resource<User> {
        return Resource.Error("Регистрация отключена. Используйте ключ входа из Telegram-бота.")
    }
    
    override suspend fun checkUsernameAvailability(username: String): Resource<Boolean> {
        return try {
            val result = apiService.checkUsername(username)
            Resource.Success(result["available"] == true)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Не удалось проверить имя")
        }
    }
    
    override suspend fun logout() {
        try {
            apiService.logout()
        } catch (_: Exception) {
            // Ignore server errors
        }
        dataStore.edit { prefs ->
            prefs.clear()
        }
    }
    
    override suspend fun getCurrentUserId(): String? {
        return dataStore.data.map { it[userIdKey] }.first()
    }
}
