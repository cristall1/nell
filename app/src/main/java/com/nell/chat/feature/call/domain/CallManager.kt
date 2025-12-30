package com.nell.chat.feature.call.domain

import android.util.Log
import com.nell.chat.core.signaling.SignalingManager
import com.nell.chat.feature.call.domain.model.Call
import com.nell.chat.feature.call.domain.model.CallType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.webrtc.SurfaceViewRenderer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * CallManager - Manages call state and coordinates between WebRTC and Signaling.
 * This is a high-level abstraction that can be used by ViewModels.
 */
@Singleton
class CallManager @Inject constructor(
    private val signalingManager: SignalingManager
) {
    companion object {
        private const val TAG = "CallManager"
    }
    
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    
    // Current call
    private val _currentCall = MutableStateFlow<Call?>(null)
    val currentCall: StateFlow<Call?> = _currentCall.asStateFlow()
    
    // Call state
    private val _callState = MutableStateFlow<CallState>(CallState.Idle)
    val callState: StateFlow<CallState> = _callState.asStateFlow()
    
    // Mute state
    private var isMuted = false
    private var isCameraEnabled = true
    
    private var isInitialized = false
    
    init {
        observeCallEvents()
    }
    
    /**
     * Initialize the call manager with user credentials.
     */
    fun initialize(userId: String, serverUrl: String, token: String? = null) {
        if (isInitialized) return
        signalingManager.connect(userId, token)
        isInitialized = true
        Log.d(TAG, "CallManager initialized for user: $userId")
    }
    
    private fun observeCallEvents() {
        // Observe incoming calls
        scope.launch {
            signalingManager.incomingCallFlow.collect { incomingCall ->
                Log.d(TAG, "Incoming call from ${incomingCall.callerName}")
                _currentCall.value = Call(
                    callId = incomingCall.callId,
                    callerId = incomingCall.callerId,
                    type = if (incomingCall.callType == "video") CallType.VIDEO else CallType.AUDIO
                )
                _callState.value = CallState.Ringing
            }
        }
        
        // Observe call state updates
        scope.launch {
            signalingManager.callStateFlow.collect { update ->
                when (update.status) {
                    "ACTIVE" -> _callState.value = CallState.Connected
                    "ENDED" -> {
                        _callState.value = CallState.Ended
                        _currentCall.value = null
                    }
                    "DECLINED" -> {
                        _callState.value = CallState.Declined
                        _currentCall.value = null
                    }
                }
            }
        }
    }
    
    /**
     * Start an outgoing call.
     */
    fun startCall(
        calleeId: String,
        callType: CallType,
        localView: SurfaceViewRenderer,
        remoteView: SurfaceViewRenderer
    ) {
        Log.d(TAG, "Starting call to $calleeId")
        _callState.value = CallState.Connecting
        // Actual WebRTC logic is handled in CallScreen
    }
    
    /**
     * Accept an incoming call.
     */
    fun acceptCall(
        call: Call,
        localView: SurfaceViewRenderer,
        remoteView: SurfaceViewRenderer
    ) {
        Log.d(TAG, "Accepting call: ${call.callId}")
        _callState.value = CallState.Connecting
        // Actual WebRTC logic is handled in CallScreen
    }
    
    /**
     * Decline an incoming call.
     */
    fun declineCall() {
        _currentCall.value?.let { call ->
            signalingManager.declineCall(call.callId)
        }
        _callState.value = CallState.Idle
        _currentCall.value = null
    }
    
    /**
     * End the current call.
     */
    fun endCall() {
        signalingManager.endCall()
        _callState.value = CallState.Ended
        _currentCall.value = null
    }
    
    /**
     * Toggle microphone mute state.
     */
    fun toggleMute(): Boolean {
        isMuted = !isMuted
        return isMuted
    }
    
    /**
     * Toggle camera on/off.
     */
    fun toggleCamera(): Boolean {
        isCameraEnabled = !isCameraEnabled
        return isCameraEnabled
    }
    
    /**
     * Switch between front and back camera.
     */
    fun switchCamera() {
        // Handled by WebRTCClient directly in CallScreen
    }
    
    /**
     * Release resources.
     */
    fun release() {
        _callState.value = CallState.Idle
        _currentCall.value = null
    }
}
