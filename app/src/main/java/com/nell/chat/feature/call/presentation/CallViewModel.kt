package com.nell.chat.feature.call.presentation

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nell.chat.core.di.NetworkModule
import com.nell.chat.feature.call.domain.CallManager
import com.nell.chat.feature.call.domain.CallState
import com.nell.chat.feature.call.domain.model.Call
import com.nell.chat.feature.call.domain.model.CallType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.webrtc.SurfaceViewRenderer
import javax.inject.Inject

/**
 * ViewModel for managing call UI state.
 */
@HiltViewModel
class CallViewModel @Inject constructor(
    private val callManager: CallManager,
    private val dataStore: DataStore<Preferences>
) : ViewModel() {
    
    companion object {
        private val USER_ID_KEY = stringPreferencesKey("user_id")
    }
    
    // Current call from CallManager
    val currentCall: StateFlow<Call?> = callManager.currentCall
    val callState: StateFlow<CallState> = callManager.callState
    
    // UI State
    private val _uiState = MutableStateFlow(CallUiState())
    val uiState: StateFlow<CallUiState> = _uiState.asStateFlow()
    
    private var isInitialized = false
    
    init {
        // Observe call state changes
        viewModelScope.launch {
            callManager.callState.collect { state ->
                _uiState.update { it.copy(callState = state) }
            }
        }
        
        // Auto-initialize with stored user ID
        viewModelScope.launch {
            initializeWithStoredUser()
        }
    }
    
    /**
     * Initialize with stored user credentials.
     */
    private suspend fun initializeWithStoredUser() {
        if (isInitialized) return
        
        try {
            val userId = dataStore.data.map { prefs ->
                prefs[USER_ID_KEY]
            }.first()
            
            if (!userId.isNullOrEmpty()) {
                callManager.initialize(userId, NetworkModule.WEBSOCKET_URL)
                isInitialized = true
            }
        } catch (e: Exception) {
            // User not logged in yet
        }
    }
    
    /**
     * Initialize the call manager with user ID and server URL.
     */
    fun initialize(userId: String, serverUrl: String) {
        if (isInitialized) return
        callManager.initialize(userId, serverUrl)
        isInitialized = true
    }
    
    /**
     * Start an outgoing video/audio call.
     */
    fun startCall(
        calleeId: String,
        callType: CallType,
        localView: SurfaceViewRenderer,
        remoteView: SurfaceViewRenderer
    ) {
        callManager.startCall(calleeId, callType, localView, remoteView)
    }
    
    /**
     * Accept an incoming call.
     */
    fun acceptCall(
        call: Call,
        localView: SurfaceViewRenderer,
        remoteView: SurfaceViewRenderer
    ) {
        callManager.acceptCall(call, localView, remoteView)
    }
    
    /**
     * Decline an incoming call.
     */
    fun declineCall() {
        callManager.declineCall()
    }
    
    /**
     * End the current call.
     */
    fun endCall() {
        callManager.endCall()
    }
    
    /**
     * Toggle microphone mute state.
     */
    fun toggleMute() {
        val isMuted = callManager.toggleMute()
        _uiState.update { it.copy(isMuted = isMuted) }
    }
    
    /**
     * Toggle camera on/off.
     */
    fun toggleCamera() {
        val isCameraEnabled = callManager.toggleCamera()
        _uiState.update { it.copy(isCameraEnabled = isCameraEnabled) }
    }
    
    /**
     * Switch between front and back camera.
     */
    fun switchCamera() {
        callManager.switchCamera()
        _uiState.update { it.copy(isFrontCamera = !it.isFrontCamera) }
    }
    
    override fun onCleared() {
        super.onCleared()
        callManager.release()
    }
}

/**
 * UI state for call screen.
 */
data class CallUiState(
    val callState: CallState = CallState.Idle,
    val isMuted: Boolean = false,
    val isCameraEnabled: Boolean = true,
    val isFrontCamera: Boolean = true,
    val callDuration: Int = 0
)
