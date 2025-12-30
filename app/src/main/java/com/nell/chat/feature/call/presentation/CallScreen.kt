package com.nell.chat.feature.call.presentation

import android.Manifest
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.nell.chat.core.signaling.CallStateUpdate
import com.nell.chat.core.signaling.SignalingManager
import com.nell.chat.core.signaling.WebRTCSignal
import com.nell.chat.core.ui.theme.NellChatColors
import com.nell.chat.feature.call.data.webrtc.WebRTCClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.SurfaceViewRenderer

/**
 * CallScreen - Full P2P video/audio call with WebRTC and Socket.IO.
 * 
 * @param callId Format: "video_userId_displayName" or "audio_userId_displayName"
 * @param isIncoming True if answering an incoming call
 */
@Composable
fun CallScreen(
    callId: String,
    isIncoming: Boolean = false,
    signalingManager: SignalingManager,
    onEndCall: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    
    // Parse call info
    val callParts = remember(callId) { callId.split("_", limit = 3) }
    val isVideoCall = remember(callId) { callParts.getOrNull(0) == "video" }
    val targetUserId = remember(callId) { callParts.getOrNull(1) ?: "" }
    val targetDisplayName = remember(callId) { 
        callParts.getOrNull(2) ?: callParts.getOrNull(1) ?: "Пользователь"
    }
    
    // Debug log
    android.util.Log.d("CallScreen", "📞 CallScreen started: callId=$callId, isIncoming=$isIncoming, targetUserId=$targetUserId")
    
    // UI State
    var callState by remember { mutableStateOf<CallState>(CallState.Connecting) }
    var callDuration by remember { mutableIntStateOf(0) }
    var isMuted by remember { mutableStateOf(false) }
    var isCameraEnabled by remember { mutableStateOf(true) }
    var showControls by remember { mutableStateOf(true) }
    var hasPermissions by remember { mutableStateOf(false) }
    
    // Renderers
    var localRenderer by remember { mutableStateOf<SurfaceViewRenderer?>(null) }
    var remoteRenderer by remember { mutableStateOf<SurfaceViewRenderer?>(null) }
    
    // WebRTC Client
    var webrtcClient by remember { mutableStateOf<WebRTCClient?>(null) }
    var remoteDescriptionSet by remember { mutableStateOf(false) }
    
    // Permissions
    val requiredPermissions = remember {
        val base = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (isVideoCall) {
            base.add(Manifest.permission.CAMERA)
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            base.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        base.toTypedArray()
    }
    
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasPermissions = permissions.values.all { it }
        if (!hasPermissions) {
            callState = CallState.Error("Требуется разрешение")
        }
    }
    
    // Initialize WebRTC Client
    LaunchedEffect(Unit) {
        permissionLauncher.launch(requiredPermissions)
    }
    
    // Setup WebRTC when permissions granted
    // For audio calls: don't need renderers. For video calls: need both renderers.
    val renderersReady = if (isVideoCall) (localRenderer != null && remoteRenderer != null) else true
    
    LaunchedEffect(hasPermissions, renderersReady) {
        if (hasPermissions && renderersReady && webrtcClient == null) {
            android.util.Log.d("CallScreen", "📞 Starting WebRTC setup, isVideoCall=$isVideoCall, renderersReady=$renderersReady")
            val client = WebRTCClient(
                context = context,
                iceCandidateListener = { candidate ->
                    signalingManager.sendIceCandidate(candidate)
                },
                onConnectionStateChange = { state ->
                    when (state) {
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED -> {
                            callState = CallState.Connected
                        }
                        PeerConnection.IceConnectionState.DISCONNECTED,
                        PeerConnection.IceConnectionState.FAILED -> {
                            callState = CallState.Ended
                        }
                        else -> {}
                    }
                },
                onRemoteStream = { stream ->
                    // Remote video is added via addSink in WebRTCClient
                }
            )
            
            webrtcClient = client
            
            client.initialize {
                scope.launch {
                try {
                    android.util.Log.d("CallScreen", "📞 WebRTC initialized, setting up...")
                    // Only init renderers for video calls
                    if (isVideoCall && localRenderer != null && remoteRenderer != null) {
                        client.initRenderers(localRenderer!!, remoteRenderer!!)
                    }
                    client.startLocalCapture(enableVideo = isVideoCall)
                    
                    // Small delay to ensure audio/video sources are ready
                    kotlinx.coroutines.delay(500)
                    
                    // CRITICAL: For incoming calls, set up callId BEFORE PeerConnection
                    // so ICE candidates are sent with correct callId!
                    if (isIncoming) {
                        signalingManager.prepareForIncomingCall(callId)
                    }
                    
                    client.createPeerConnection()
                    android.util.Log.d("CallScreen", "📞 PeerConnection created, isIncoming=$isIncoming")
                    
                    // Another small delay for peer connection to be ready
                    kotlinx.coroutines.delay(200)
                    
                    if (!isIncoming) {
                        // Outgoing call - create offer
                        android.util.Log.d("CallScreen", "📞 Creating offer for $targetUserId...")
                        callState = CallState.Ringing
                        client.createOffer { offer ->
                            android.util.Log.d("CallScreen", "📞 Offer created, sending to $targetUserId")
                            signalingManager.createCall(
                                calleeId = targetUserId,
                                calleeName = targetDisplayName,
                                callType = if (isVideoCall) "video" else "audio",
                                offer = offer
                            )
                        }
                    } else {
                        // Incoming call - get the stored offer and create answer
                        android.util.Log.d("CallScreen", "📞 Incoming call, getting stored offer...")
                        callState = CallState.Connecting
                        
                        val pendingOffer = signalingManager.consumePendingOffer()
                        if (pendingOffer != null) {
                            android.util.Log.d("CallScreen", "📞 Got pending offer, setting remote description...")
                            client.setRemoteDescription(pendingOffer) {
                                android.util.Log.d("CallScreen", "📞 Remote description set, creating answer...")
                                client.createAnswer { answer ->
                                    android.util.Log.d("CallScreen", "📞 Answer created, sending...")
                                    signalingManager.answerCall(callId, answer)
                                    callState = CallState.Connecting
                                }
                            }
                        } else {
                            android.util.Log.e("CallScreen", "📞 ERROR: No pending offer found!")
                            callState = CallState.Error("Ошибка: offer не найден")
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.e("CallScreen", "📞 Error in WebRTC setup", e)
                    callState = CallState.Error("Ошибка подключения")
                }
                } // end scope.launch
            }
        }
    }
    
    // Listen for signaling events
    LaunchedEffect(webrtcClient) {
        // WebRTC signals (answers)
        scope.launch {
            signalingManager.webrtcSignalFlow.collect { signal ->
                when (signal) {
                    is WebRTCSignal.Answer -> {
                        // CRITICAL: Only process Answer once to prevent "wrong state: stable" error
                        if (!remoteDescriptionSet) {
                            android.util.Log.d("CallScreen", "📞 Processing Answer (first time)")
                            remoteDescriptionSet = true
                            webrtcClient?.setRemoteDescription(signal.sdp) {
                                callState = CallState.Connected
                            }
                        } else {
                            android.util.Log.w("CallScreen", "⚠️ Ignoring duplicate Answer")
                        }
                    }
                    is WebRTCSignal.Offer -> {
                        // For incoming calls - also guard against duplicates
                        if (!remoteDescriptionSet) {
                            android.util.Log.d("CallScreen", "📞 Processing Offer (first time)")
                            remoteDescriptionSet = true
                            webrtcClient?.setRemoteDescription(signal.sdp) {
                                webrtcClient?.createAnswer { answer ->
                                    signalingManager.answerCall(callId, answer)
                                }
                            }
                        } else {
                            android.util.Log.w("CallScreen", "⚠️ Ignoring duplicate Offer")
                        }
                    }
                }
            }
        }
        
        // ICE candidates
        scope.launch {
            signalingManager.iceCandidateFlow.collect { candidate ->
                webrtcClient?.addIceCandidate(candidate)
            }
        }
        
        // Call state updates
        scope.launch {
            signalingManager.callStateFlow.collect { update ->
                when (update.status) {
                    "ACTIVE" -> callState = CallState.Connected
                    "ENDED" -> callState = CallState.Ended
                    "DECLINED" -> callState = CallState.Rejected
                    "MISSED" -> callState = CallState.Error("Абонент недоступен")
                }
            }
        }
    }
    
    // Call timer
    LaunchedEffect(callState) {
        if (callState == CallState.Connected) {
            while (true) {
                delay(1000)
                callDuration++
            }
        }
    }
    
    // Auto-hide controls
    LaunchedEffect(showControls, callState) {
        if (showControls && callState == CallState.Connected) {
            delay(5000)
            showControls = false
        }
    }
    
    // Handle call end states
    LaunchedEffect(callState) {
        when (callState) {
            is CallState.Ended, is CallState.Rejected -> {
                delay(1500)
                onEndCall()
            }
            is CallState.Error -> {
                delay(3000)
                onEndCall()
            }
            else -> {}
        }
    }
    
    // Cleanup
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_DESTROY) {
                signalingManager.endCall()
                webrtcClient?.release()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            signalingManager.endCall()
            webrtcClient?.release()
        }
    }
    
    // === UI ===
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A1A2E))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { showControls = !showControls }
    ) {
        // Remote Video
        if (isVideoCall) {
            AndroidView(
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setZOrderMediaOverlay(false)
                        remoteRenderer = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        
        // Local Video PiP
        if (isVideoCall && isCameraEnabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(120.dp, 160.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceViewRenderer(ctx).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setZOrderMediaOverlay(true)
                            localRenderer = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        
        // Audio call UI
        if (!isVideoCall || !isCameraEnabled) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .clip(CircleShape)
                        .background(NellChatColors.TelegramBlue.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = targetDisplayName.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                        style = MaterialTheme.typography.displayLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Text(
                    text = targetDisplayName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = when (callState) {
                        is CallState.Connecting -> "Подключение..."
                        is CallState.Ringing -> "Вызов..."
                        is CallState.Connected -> formatDuration(callDuration)
                        is CallState.Ended -> "Завершено"
                        is CallState.Rejected -> "Отклонено"
                        is CallState.Error -> (callState as CallState.Error).message
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (callState is CallState.Error) Color(0xFFE57373) 
                            else Color.White.copy(alpha = 0.7f)
                )
            }
        }
        
        // Controls
        AnimatedVisibility(
            visible = showControls || callState != CallState.Connected,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = if (isVideoCall) "Видеозвонок" else "Голосовой звонок",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    if (callState == CallState.Connected) {
                        Text(
                            text = formatDuration(callDuration),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                }
                
                // Bottom controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(32.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CallButton(
                        icon = if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        label = if (isMuted) "Вкл" else "Откл",
                        isActive = !isMuted,
                        onClick = { 
                            isMuted = webrtcClient?.toggleMute() ?: isMuted
                        }
                    )
                    
                    IconButton(
                        onClick = {
                            signalingManager.endCall()
                            webrtcClient?.release()
                            onEndCall()
                        },
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(NellChatColors.CallDecline)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CallEnd,
                            contentDescription = "Завершить",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    
                    if (isVideoCall) {
                        CallButton(
                            icon = if (isCameraEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                            label = if (isCameraEnabled) "Откл" else "Вкл",
                            isActive = isCameraEnabled,
                            onClick = {
                                isCameraEnabled = webrtcClient?.toggleCamera() ?: isCameraEnabled
                            }
                        )
                    } else {
                        Spacer(modifier = Modifier.size(56.dp))
                    }
                }
                
                // Switch camera
                if (isVideoCall && isCameraEnabled) {
                    IconButton(
                        onClick = { webrtcClient?.switchCamera() },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(16.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.5f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cameraswitch,
                            contentDescription = "Переключить камеру",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CallButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(
                    if (isActive) Color.White.copy(alpha = 0.2f)
                    else Color.White.copy(alpha = 0.1f)
                )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) Color.White else Color.White.copy(alpha = 0.5f),
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.7f)
        )
    }
}

private fun formatDuration(seconds: Int): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hours > 0) String.format("%d:%02d:%02d", hours, minutes, secs)
    else String.format("%02d:%02d", minutes, secs)
}

sealed class CallState {
    data object Connecting : CallState()
    data object Ringing : CallState()
    data object Connected : CallState()
    data object Ended : CallState()
    data object Rejected : CallState()
    data class Error(val message: String) : CallState()
}
