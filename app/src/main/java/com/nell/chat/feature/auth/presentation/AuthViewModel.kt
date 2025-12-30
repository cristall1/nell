package com.nell.chat.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nell.chat.core.util.Resource
import com.nell.chat.feature.auth.domain.model.User
import com.nell.chat.feature.auth.domain.repository.AuthRepository
import com.nell.chat.feature.auth.domain.usecase.CheckUsernameUseCase
import com.nell.chat.feature.auth.domain.usecase.LoginUseCase
import com.nell.chat.feature.auth.domain.usecase.RegisterUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val loginUseCase: LoginUseCase,
    private val registerUseCase: RegisterUseCase,
    private val checkUsernameUseCase: CheckUsernameUseCase
) : ViewModel() {
    
    val isLoggedIn: StateFlow<Boolean> = authRepository.isLoggedIn
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    
    private val _loginState = MutableStateFlow(AuthState())
    val loginState: StateFlow<AuthState> = _loginState.asStateFlow()
    
    private val _registerState = MutableStateFlow(RegisterState())
    val registerState: StateFlow<RegisterState> = _registerState.asStateFlow()
    
    private val _usernameAvailability = MutableStateFlow<UsernameAvailability>(UsernameAvailability.Idle)
    val usernameAvailability: StateFlow<UsernameAvailability> = _usernameAvailability.asStateFlow()
    
    private val _events = MutableSharedFlow<AuthEvent>()
    val events = _events.asSharedFlow()
    
    private var checkUsernameJob: Job? = null
    
    fun loginWithKey(key: String) {
        viewModelScope.launch {
            _loginState.value = _loginState.value.copy(isLoading = true, error = null)
            
            when (val result = loginUseCase(key)) {
                is Resource.Success -> {
                    _loginState.value = _loginState.value.copy(
                        isLoading = false,
                        user = result.data
                    )
                    _events.emit(AuthEvent.LoginSuccess)
                }
                is Resource.Error -> {
                    _loginState.value = _loginState.value.copy(
                        isLoading = false,
                        error = result.message
                    )
                }
                is Resource.Loading -> {
                    _loginState.value = _loginState.value.copy(isLoading = true)
                }
            }
        }
    }
    
    fun register(
        username: String,
        password: String,
        confirmPassword: String,
        displayName: String
    ) {
        viewModelScope.launch {
            _registerState.value = _registerState.value.copy(isLoading = true, error = null)
            
            when (val result = registerUseCase(username, password, confirmPassword, displayName)) {
                is Resource.Success -> {
                    _registerState.value = _registerState.value.copy(
                        isLoading = false,
                        user = result.data
                    )
                    _events.emit(AuthEvent.RegisterSuccess)
                }
                is Resource.Error -> {
                    _registerState.value = _registerState.value.copy(
                        isLoading = false,
                        error = result.message
                    )
                }
                is Resource.Loading -> {
                    _registerState.value = _registerState.value.copy(isLoading = true)
                }
            }
        }
    }
    
    fun checkUsername(username: String) {
        checkUsernameJob?.cancel()
        
        if (username.isBlank() || username.length < 3) {
            _usernameAvailability.value = UsernameAvailability.Idle
            return
        }
        
        checkUsernameJob = viewModelScope.launch {
            _usernameAvailability.value = UsernameAvailability.Checking
            
            // Add debounce delay
            kotlinx.coroutines.delay(500)
            
            when (val result = checkUsernameUseCase(username)) {
                is Resource.Success -> {
                    _usernameAvailability.value = if (result.data == true) {
                        UsernameAvailability.Available
                    } else {
                        UsernameAvailability.Taken
                    }
                }
                is Resource.Error -> {
                    // On error, assume username is available (server will validate during registration)
                    _usernameAvailability.value = UsernameAvailability.Available
                }
                is Resource.Loading -> {
                    _usernameAvailability.value = UsernameAvailability.Checking
                }
            }
        }
    }
    
    fun clearLoginError() {
        _loginState.value = _loginState.value.copy(error = null)
    }
    
    fun clearRegisterError() {
        _registerState.value = _registerState.value.copy(error = null)
    }
}

data class AuthState(
    val isLoading: Boolean = false,
    val user: User? = null,
    val error: String? = null
)

data class RegisterState(
    val isLoading: Boolean = false,
    val user: User? = null,
    val error: String? = null
)

sealed class UsernameAvailability {
    data object Idle : UsernameAvailability()
    data object Checking : UsernameAvailability()
    data object Available : UsernameAvailability()
    data object Taken : UsernameAvailability()
    data class Error(val message: String) : UsernameAvailability()
}

sealed class AuthEvent {
    data object LoginSuccess : AuthEvent()
    data object RegisterSuccess : AuthEvent()
}
