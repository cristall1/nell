package com.nell.chat.feature.profile.presentation

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nell.chat.core.network.ApiService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val apiService: ApiService
) : ViewModel() {
    
    companion object {
        private const val TAG = "ProfileViewModel"
    }
    
    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()
    
    fun loadUser(userId: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            
            try {
                if (userId == null) {
                    // Load current user profile
                    val user = apiService.getCurrentUser()
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            isOwnProfile = true,
                            userId = user.id,
                            username = user.username,
                            displayName = user.displayName ?: user.username,
                            avatarUrl = user.avatarUrl ?: "",
                            bio = user.bio ?: "",
                            phone = "",
                            isOnline = true,
                            lastSeen = System.currentTimeMillis()
                        )
                    }
                } else {
                    // Load other user's profile
                    val user = apiService.getUser(userId)
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            isOwnProfile = false,
                            userId = user.id,
                            username = user.username,
                            displayName = user.displayName ?: user.username,
                            avatarUrl = user.avatarUrl ?: "",
                            bio = user.bio ?: "",
                            phone = "",
                            isOnline = user.isOnline,
                            lastSeen = parseLastSeen(user.lastSeen),
                            chatId = userId // Will be used to create chat
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error loading profile", e)
                _uiState.update { it.copy(isLoading = false, error = e.message) }
            }
        }
    }
    
    fun updateProfile(displayName: String, bio: String) {
        viewModelScope.launch {
            try {
                val updates = mutableMapOf<String, String>()
                if (displayName.isNotBlank()) updates["displayName"] = displayName
                if (bio.isNotBlank()) updates["bio"] = bio
                
                val user = apiService.updateProfile(updates)
                _uiState.update { state ->
                    state.copy(
                        displayName = user.displayName ?: user.username,
                        bio = user.bio ?: ""
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error updating profile", e)
            }
        }
    }
    
    private fun parseLastSeen(lastSeen: String?): Long {
        if (lastSeen == null) return 0L
        return try {
            val format = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
            format.timeZone = java.util.TimeZone.getTimeZone("UTC")
            format.parse(lastSeen)?.time ?: 0L
        } catch (e: Exception) {
            0L
        }
    }
}

data class ProfileUiState(
    val isLoading: Boolean = true,
    val isOwnProfile: Boolean = true,
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    val bio: String = "",
    val phone: String = "",
    val isOnline: Boolean = false,
    val lastSeen: Long = 0L,
    val chatId: String = "",
    val error: String? = null
)
