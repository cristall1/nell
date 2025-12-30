package com.nell.chat.core.signaling

import android.util.Log
import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.webrtc.IceCandidate
import org.webrtc.SessionDescription
import javax.inject.Inject
import javax.inject.Singleton

/**
 * SignalingManager - Global Singleton for Socket.IO signaling.
 * Lives as long as the app is running. Handles all WebRTC signaling events.
 */
@Singleton
class SignalingManager @Inject constructor() {
    
    companion object {
        private const val TAG = "SignalingManager"
        private const val SERVER_URL = "http://91.200.13.114:3000"
    }
    
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    
    private var socket: Socket? = null
    private var currentUserId: String? = null
    private var currentCallId: String? = null
    private var isCaller = false
    
    // Connection state
    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()
    
    // Incoming call events
    private val _incomingCallFlow = MutableSharedFlow<IncomingCall>(replay = 1, extraBufferCapacity = 1)
    val incomingCallFlow: SharedFlow<IncomingCall> = _incomingCallFlow.asSharedFlow()
    
    // Call state updates
    private val _callStateFlow = MutableSharedFlow<CallStateUpdate>(extraBufferCapacity = 5)
    val callStateFlow: SharedFlow<CallStateUpdate> = _callStateFlow.asSharedFlow()
    
    // WebRTC signals (offer/answer)
    private val _webrtcSignalFlow = MutableSharedFlow<WebRTCSignal>(extraBufferCapacity = 10)
    val webrtcSignalFlow: SharedFlow<WebRTCSignal> = _webrtcSignalFlow.asSharedFlow()
    
    // ICE candidates
    private val _iceCandidateFlow = MutableSharedFlow<IceCandidate>(extraBufferCapacity = 20)
    val iceCandidateFlow: SharedFlow<IceCandidate> = _iceCandidateFlow.asSharedFlow()
    
    // Store pending offer for incoming calls - CallScreen will retrieve this
    private var pendingIncomingOffer: SessionDescription? = null
    
    /**
     * Connect to signaling server when user logs in.
     * @param userId User ID to register
     * @param token JWT token for authentication
     */
    fun connect(userId: String, token: String? = null) {
        if (socket?.connected() == true && currentUserId == userId) {
            Log.d(TAG, "Already connected as $userId")
            return
        }
        
        disconnect()
        currentUserId = userId
        
        try {
            Log.d(TAG, "Connecting to $SERVER_URL as $userId")
            
            val options = IO.Options().apply {
                forceNew = true
                reconnection = true
                reconnectionAttempts = Int.MAX_VALUE
                reconnectionDelay = 1000
                reconnectionDelayMax = 5000
                timeout = 20000
                transports = arrayOf("websocket")
                upgrade = false
                // CRITICAL FIX: Pass JWT token for server authentication if provided
                if (!token.isNullOrEmpty()) {
                    auth = mapOf("token" to token)
                    Log.d(TAG, "✅ Connecting with auth token")
                } else {
                    Log.w(TAG, "⚠️ No token provided - server may reject connection")
                }
            }
            
            socket = IO.socket(SERVER_URL, options)
            setupListeners()
            socket?.connect()
            
        } catch (e: Exception) {
            Log.e(TAG, "Connection error", e)
            _connectionState.value = ConnectionState.ERROR
        }
    }
    
    private fun setupListeners() {
        socket?.apply {
            // DEBUG: Log ALL events
            onAnyIncoming { args ->
                Log.d(TAG, "📨 ANY EVENT: ${args.contentToString()}")
            }
            
            // Connection events
            on(Socket.EVENT_CONNECT) {
                Log.d(TAG, "✅ Connected to signaling server")
                _connectionState.value = ConnectionState.CONNECTED
                
                // Register user for calls
                currentUserId?.let { userId ->
                    emit("user:register", JSONObject().put("userId", userId))
                    Log.d(TAG, "📞 Registered for calls: $userId")
                }
            }
            
            on(Socket.EVENT_DISCONNECT) {
                Log.d(TAG, "❌ Disconnected from signaling server")
                _connectionState.value = ConnectionState.DISCONNECTED
            }
            
            on(Socket.EVENT_CONNECT_ERROR) { args ->
                val error = args.getOrNull(0)?.toString() ?: "Unknown error"
                Log.e(TAG, "❌ Connection error: $error")
                
                // Check if it's an authentication error
                if (error.contains("Authentication", ignoreCase = true) || 
                    error.contains("auth", ignoreCase = true) ||
                    error.contains("unauthorized", ignoreCase = true)) {
                    Log.e(TAG, "⚠️ AUTHENTICATION FAILED - Token may be invalid or expired")
                }
                
                _connectionState.value = ConnectionState.ERROR
            }
            
            // ===== INCOMING CALL =====
            on("call:incoming") { args ->
                Log.d(TAG, "🔥🔥🔥 CALL:INCOMING EVENT RECEIVED! Args count: ${args.size}")
                Log.d(TAG, "🔥 Raw args: ${args.contentToString()}")
                try {
                    val data = args[0] as JSONObject
                    Log.d(TAG, "🔥 Parsed JSON: $data")
                    val callId = data.getString("callId")
                    val callerId = data.getString("callerId")
                    val callType = data.optString("type", "video")
                    val callerName = data.optString("callerName", callerId)
                    
                    Log.d(TAG, "📞 Incoming call from $callerName ($callerId)")
                    
                    val offer = data.optJSONObject("offer")?.let { offerJson ->
                        SessionDescription(
                            SessionDescription.Type.OFFER,
                            offerJson.getString("sdp")
                        )
                    }
                    
                    // IMPORTANT: Store offer for CallScreen to use when user accepts
                    pendingIncomingOffer = offer
                    Log.d(TAG, "📞 Stored pending offer: ${offer != null}")
                    
                    scope.launch {
                        _incomingCallFlow.emit(IncomingCall(
                            callId = callId,
                            callerId = callerId,
                            callerName = callerName,
                            callType = callType,
                            offer = offer
                        ))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing incoming call", e)
                }
            }
            
            // ===== CALL ANSWER =====
            on("call:answer") { args ->
                try {
                    val data = args[0] as JSONObject
                    val answerJson = data.optJSONObject("answer") ?: data
                    
                    val answer = SessionDescription(
                        SessionDescription.Type.ANSWER,
                        answerJson.getString("sdp")
                    )
                    
                    Log.d(TAG, "📞 Received answer")
                    scope.launch {
                        _webrtcSignalFlow.emit(WebRTCSignal.Answer(answer))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing answer", e)
                }
            }
            
            // ===== CALL STATE UPDATE =====
            on("call:update") { args ->
                try {
                    val data = args[0] as JSONObject
                    val status = data.getString("status")
                    val callId = data.optString("callId", currentCallId ?: "")
                    
                    Log.d(TAG, "📞 Call status: $status")
                    scope.launch {
                        _callStateFlow.emit(CallStateUpdate(callId, status))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing call update", e)
                }
            }
            
            // ===== CALL ENDED =====
            on("call:end") { args ->
                Log.d(TAG, "📞 Call ended")
                scope.launch {
                    _callStateFlow.emit(CallStateUpdate(currentCallId ?: "", "ENDED"))
                }
                currentCallId = null
            }
            
            // ===== CALL DECLINED =====
            on("call:decline") { args ->
                Log.d(TAG, "📞 Call declined")
                scope.launch {
                    _callStateFlow.emit(CallStateUpdate(currentCallId ?: "", "DECLINED"))
                }
                currentCallId = null
            }
            
            // ===== ICE CANDIDATE =====
            on("ice:candidate") { args ->
                try {
                    val data = args[0] as JSONObject
                    val candidateData = data.optJSONObject("candidate") ?: data
                    
                    val candidate = IceCandidate(
                        candidateData.getString("sdpMid"),
                        candidateData.getInt("sdpMLineIndex"),
                        candidateData.getString("candidate")
                    )
                    
                    Log.d(TAG, "📞 Received ICE candidate")
                    scope.launch {
                        _iceCandidateFlow.emit(candidate)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing ICE candidate", e)
                }
            }
        }
    }
    
    /**
     * Create a new outgoing call.
     */
    fun createCall(
        calleeId: String,
        calleeName: String,
        callType: String,
        offer: SessionDescription
    ): String {
        val callId = "${currentUserId}_${calleeId}_${System.currentTimeMillis()}"
        currentCallId = callId
        isCaller = true
        
        val data = JSONObject().apply {
            put("callId", callId)
            put("callerId", currentUserId)
            put("callerName", calleeName) // Our name for the receiver
            put("calleeId", calleeId)
            put("type", callType)
            put("offer", JSONObject().apply {
                put("type", "offer")
                put("sdp", offer.description)
            })
            put("createdAt", System.currentTimeMillis())
        }
        
        socket?.emit("call:created", data)
        Log.d(TAG, "📞 Call created: $callId -> $calleeId")
        return callId
    }
    
    /**
     * Answer an incoming call.
     */
    fun answerCall(callId: String, answer: SessionDescription) {
        currentCallId = callId
        isCaller = false
        
        val data = JSONObject().apply {
            put("callId", callId)
            put("answer", JSONObject().apply {
                put("type", "answer")
                put("sdp", answer.description)
            })
        }
        
        socket?.emit("call:answer", data)
        Log.d(TAG, "📞 Call answered: $callId")
    }
    
    /**
     * Decline an incoming call.
     */
    fun declineCall(callId: String) {
        val data = JSONObject().put("callId", callId)
        socket?.emit("call:decline", data)
        Log.d(TAG, "📞 Call declined: $callId")
    }
    
    /**
     * End the current call.
     */
    fun endCall() {
        currentCallId?.let { callId ->
            val data = JSONObject().put("callId", callId)
            socket?.emit("call:end", data)
            Log.d(TAG, "📞 Call ended: $callId")
        }
        currentCallId = null
    }
    
    /**
     * Send ICE candidate to remote peer.
     */
    fun sendIceCandidate(candidate: IceCandidate) {
        Log.d(TAG, "📞 Sending ICE candidate: callId=$currentCallId, isCaller=$isCaller, sdpMid=${candidate.sdpMid}")
        val data = JSONObject().apply {
            put("callId", currentCallId)
            put("candidate", JSONObject().apply {
                put("candidate", candidate.sdp)
                put("sdpMid", candidate.sdpMid)
                put("sdpMLineIndex", candidate.sdpMLineIndex)
            })
            put("isCaller", isCaller)
        }
        
        socket?.emit("ice:candidate", data)
    }
    
    /**
     * Disconnect from server.
     */
    fun disconnect() {
        socket?.disconnect()
        socket?.off()
        socket = null
        currentCallId = null
        _connectionState.value = ConnectionState.DISCONNECTED
        Log.d(TAG, "Disconnected")
    }
    
    fun isConnected(): Boolean = socket?.connected() == true
    fun getCurrentUserId(): String? = currentUserId
    fun getCurrentCallId(): String? = currentCallId
    fun isCaller(): Boolean = isCaller
    
    /**
     * Get and clear the pending offer for incoming calls.
     * CallScreen should call this when setting up an incoming call.
     */
    fun consumePendingOffer(): SessionDescription? {
        val offer = pendingIncomingOffer
        pendingIncomingOffer = null
        Log.d(TAG, "📞 Consumed pending offer: ${offer != null}")
        return offer
    }
    
    /**
     * CRITICAL: Call this BEFORE creating PeerConnection for incoming calls!
     * Sets up callId and isCaller so ICE candidates are sent correctly.
     */
    fun prepareForIncomingCall(callId: String) {
        currentCallId = callId
        isCaller = false
        Log.d(TAG, "📞 Prepared for incoming call: $callId, isCaller=$isCaller")
    }
}

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

data class IncomingCall(
    val callId: String,
    val callerId: String,
    val callerName: String,
    val callType: String,
    val offer: SessionDescription?
)

data class CallStateUpdate(
    val callId: String,
    val status: String
)

sealed class WebRTCSignal {
    data class Offer(val sdp: SessionDescription) : WebRTCSignal()
    data class Answer(val sdp: SessionDescription) : WebRTCSignal()
}
