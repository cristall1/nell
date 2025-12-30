package com.nell.chat.feature.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nell.chat.core.network.ApiService
import com.nell.chat.feature.auth.domain.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class UserSearchViewModel @Inject constructor(
    private val apiService: ApiService
) : ViewModel() {
    
    private val _searchResults = MutableStateFlow<List<User>>(emptyList())
    val searchResults: StateFlow<List<User>> = _searchResults.asStateFlow()
    
    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()
    
    private val _isCreatingChat = MutableStateFlow(false)
    val isCreatingChat: StateFlow<Boolean> = _isCreatingChat.asStateFlow()
    
    private val _events = MutableSharedFlow<UserSearchEvent>()
    val events = _events.asSharedFlow()
    
    fun searchUsers(username: String) {
        if (username.length < 3) {
            _searchResults.value = emptyList()
            return
        }
        
        viewModelScope.launch {
            _isSearching.value = true
            
            try {
                val usersDto = apiService.searchUsers(username.trim())
                
                val users = usersDto.map { dto ->
                    User(
                        userId = dto.id,
                        username = dto.username,
                        email = dto.email ?: "",
                        displayName = dto.displayName ?: dto.username,
                        avatarUrl = dto.avatarUrl ?: "",
                        bio = dto.bio ?: "",
                        isOnline = dto.isOnline
                    )
                }
                
                _searchResults.value = users
            } catch (e: Exception) {
                _searchResults.value = emptyList()
            }
            
            _isSearching.value = false
        }
    }
    
    fun createChatWithUser(userId: String) {
        viewModelScope.launch {
            _isCreatingChat.value = true
            
            try {
                val response = apiService.createChat(mapOf("userId" to userId))
                val chatId = response["id"] as? String
                
                if (chatId != null) {
                    _events.emit(UserSearchEvent.ChatCreated(chatId))
                } else {
                    _events.emit(UserSearchEvent.Error("Ошибка создания чата"))
                }
            } catch (e: Exception) {
                _events.emit(UserSearchEvent.Error(e.message ?: "Ошибка создания чата"))
            }
            
            _isCreatingChat.value = false
        }
    }
}

sealed class UserSearchEvent {
    data class ChatCreated(val chatId: String) : UserSearchEvent()
    data class Error(val message: String) : UserSearchEvent()
}
