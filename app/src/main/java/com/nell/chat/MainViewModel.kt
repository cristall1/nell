package com.nell.chat

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nell.chat.core.network.AppUpdateNotification
import com.nell.chat.core.network.SocketManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val socketManager: SocketManager
) : ViewModel() {
    
    private val tokenKey = stringPreferencesKey("auth_token")
    private val userIdKey = stringPreferencesKey("user_id")
    
    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()
    
    private val _userId = MutableStateFlow<String?>(null)
    val userId: StateFlow<String?> = _userId.asStateFlow()
    
    private val _token = MutableStateFlow<String?>(null)
    val token: StateFlow<String?> = _token.asStateFlow()
    
    init {
        checkAuthStatus()
    }
    
    private fun checkAuthStatus() {
        viewModelScope.launch {
            try {
                val token = dataStore.data.map { it[tokenKey] }.first()
                val id = dataStore.data.map { it[userIdKey] }.first()
                _isLoggedIn.value = !token.isNullOrBlank()
                _userId.value = id
                _token.value = token // Store for signaling auth
                
                // Connect socket when logged in
                if (!token.isNullOrBlank()) {
                    socketManager.connect(token)
                }
            } catch (e: Exception) {
                _isLoggedIn.value = false
                _userId.value = null
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    /**
     * Observe real-time update notifications from admin panel via Socket.IO
     */
    fun observeUpdateNotifications(): Flow<AppUpdateNotification> = socketManager.updateNotification
}
