package com.nell.chat.feature.call.data.webrtc

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import org.webrtc.*
import org.webrtc.audio.JavaAudioDeviceModule

/**
 * WebRTCClient - Handles WebRTC media (camera, microphone, peer connection).
 * Does NOT handle signaling - that's done by SignalingManager.
 */
class WebRTCClient(
    private val context: Context,
    private val iceCandidateListener: (IceCandidate) -> Unit,
    private val onConnectionStateChange: (PeerConnection.IceConnectionState) -> Unit,
    private val onRemoteStream: (MediaStream) -> Unit
) {
    companion object {
        private const val TAG = "WebRTCClient"
        
        private val ICE_SERVERS = listOf(
            // Google STUN servers (for direct P2P when possible)
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            
            // PUBLIC FREE TURN servers (CRITICAL for emulators/NAT traversal)
            // Note: For production, use paid Twilio/Coturn server
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:80")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:443")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:443?transport=tcp")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer()
        )
    }
    
    private val mainHandler = Handler(Looper.getMainLooper())
    
    // Core WebRTC
    private var eglBase: EglBase? = null
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    
    // Media
    private var localVideoSource: VideoSource? = null
    private var localAudioSource: AudioSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    
    // Renderers
    private var localRenderer: SurfaceViewRenderer? = null
    private var remoteRenderer: SurfaceViewRenderer? = null
    
    // State
    private var isInitialized = false
    private var isMuted = false
    private var isCameraEnabled = true
    private var isFrontCamera = true
    
    /**
     * Initialize WebRTC on main thread.
     */
    fun initialize(callback: () -> Unit = {}) {
        if (isInitialized) {
            callback()
            return
        }
        
        mainHandler.post {
            try {
                // Create EglBase
                eglBase = EglBase.create()
                
                // Initialize PeerConnectionFactory
                val initOptions = PeerConnectionFactory.InitializationOptions.builder(context)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
                PeerConnectionFactory.initialize(initOptions)
                
                // FORCE SOFTWARE ENCODING - Hardware acceleration causes SIGABRT on some devices
                // Passing null forces VP8 software codec (100% stable on all devices)
                val encoderFactory = DefaultVideoEncoderFactory(
                    null, // <--- CRITICAL: null = Software encoding (prevents native crash)
                    true, 
                    false
                )
                val decoderFactory = DefaultVideoDecoderFactory(null) // <--- null = Software
                
                // CRITICAL: Use Java Audio Device Module instead of native OpenSL ES
                // Native audio crashes on emulators and some devices
                val audioDeviceModule = JavaAudioDeviceModule.builder(context)
                    .setUseHardwareAcousticEchoCanceler(false) // Disable HW AEC (unstable)
                    .setUseHardwareNoiseSuppressor(false)      // Disable HW NS (unstable)
                    .createAudioDeviceModule()
                
                Log.d(TAG, "✅ Java Audio Device Module created (prevents native audio crash)")
                
                peerConnectionFactory = PeerConnectionFactory.builder()
                    .setVideoEncoderFactory(encoderFactory)
                    .setVideoDecoderFactory(decoderFactory)
                    .setAudioDeviceModule(audioDeviceModule) // <--- CRITICAL: Java audio (not native)
                    .createPeerConnectionFactory()
                
                // Important: Release audio module after factory is created
                audioDeviceModule.release()
                
                isInitialized = true
                Log.d(TAG, "✅ WebRTC initialized")
                callback()
                
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize WebRTC", e)
            }
        }
    }
    
    /**
     * Initialize video renderers.
     */
    fun initRenderers(local: SurfaceViewRenderer, remote: SurfaceViewRenderer) {
        mainHandler.post {
            val eglContext = eglBase?.eglBaseContext
            if (eglContext == null) {
                Log.e(TAG, "EglBase context is null, cannot init renderers")
                return@post
            }
            
            localRenderer = local
            remoteRenderer = remote
            
            // Initialize local renderer - wrap in try-catch for "Already initialized"
            try {
                local.init(eglContext, null)
                local.setEnableHardwareScaler(true)
                local.setMirror(true)
                // FIX: Prevent stretching by using SCALE_ASPECT_FILL
                local.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                // FIX: Ensure local video renders ON TOP of background (fixes black screen)
                local.setZOrderMediaOverlay(true)
                Log.d(TAG, "✅ Local renderer initialized with ASPECT_FILL + Z-Order")
            } catch (e: IllegalStateException) {
                // Already initialized - this is OK, Compose may have recomposed
                Log.w(TAG, "Local renderer already initialized (OK)", e)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to init local renderer", e)
            }
            
            // Initialize remote renderer - wrap in try-catch for "Already initialized"
            try {
                remote.init(eglContext, null)
                remote.setEnableHardwareScaler(true)
                remote.setMirror(false)
                // FIX: Prevent stretching
                remote.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                Log.d(TAG, "✅ Remote renderer initialized with ASPECT_FILL")
            } catch (e: IllegalStateException) {
                // Already initialized - this is OK
                Log.w(TAG, "Remote renderer already initialized (OK)", e)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to init remote renderer", e)
            }
        }
    }
    
    /**
     * Start capturing local video and audio.
     */
    fun startLocalCapture(enableVideo: Boolean = true) {
        val factory = peerConnectionFactory ?: return
        
        mainHandler.post {
            try {
                // Audio - wrap in try-catch for SecurityException if permission missing
                try {
                    val audioConstraints = MediaConstraints().apply {
                        mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                        mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                    }
                    
                    localAudioSource = factory.createAudioSource(audioConstraints)
                    localAudioTrack = factory.createAudioTrack("audio_track", localAudioSource)
                    localAudioTrack?.setEnabled(true)
                    Log.d(TAG, "✅ Audio source created")
                } catch (e: SecurityException) {
                    Log.e(TAG, "⚠️ RECORD_AUDIO permission missing!", e)
                    // Continue without audio - better than crash
                } catch (e: Exception) {
                    Log.e(TAG, "⚠️ Failed to create audio source", e)
                }
                
                // Video
                if (enableVideo) {
                    val enumerator = Camera2Enumerator(context)
                    val cameraName = enumerator.deviceNames.find { enumerator.isFrontFacing(it) }
                        ?: enumerator.deviceNames.firstOrNull()
                    
                    if (cameraName != null) {
                        videoCapturer = enumerator.createCapturer(cameraName, null)
                        
                        surfaceTextureHelper = SurfaceTextureHelper.create(
                            "CaptureThread", eglBase?.eglBaseContext
                        )
                        
                        localVideoSource = factory.createVideoSource(videoCapturer!!.isScreencast)
                        videoCapturer?.initialize(surfaceTextureHelper, context, localVideoSource!!.capturerObserver)
                        
                        try {
                            // 15 FPS is CRITICAL for emulator stability (30fps causes sync issues)
                            videoCapturer?.startCapture(640, 480, 15)
                            Log.d(TAG, "✅ Camera started at 640x480@15fps (emulator-optimized)")
                        } catch (e: Exception) {
                           Log.w(TAG, "Failed 640x480, trying 320x240", e)
                           try {
                               videoCapturer?.startCapture(320, 240, 15)
                               Log.d(TAG, "✅ Camera started at 320x240")
                           } catch (e2: Exception) {
                               Log.e(TAG, "⚠️ Camera failed completely - continuing AUDIO ONLY", e2)
                               // Don't crash - continue with audio only
                               videoCapturer?.dispose()
                               videoCapturer = null
                               localVideoTrack = null
                           }
                        }
                        
                        localVideoTrack = factory.createVideoTrack("video_track", localVideoSource)
                        localVideoTrack?.setEnabled(true)
                        
                        localRenderer?.let { localVideoTrack?.addSink(it) }
                    }
                }
                
                Log.d(TAG, "✅ Local capture started")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start capture", e)
            }
        }
    }
    
    /**
     * Create peer connection.
     */
    fun createPeerConnection() {
        val factory = peerConnectionFactory ?: return
        
        val config = PeerConnection.RTCConfiguration(ICE_SERVERS).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            // CRITICAL: Enable TCP candidates for reliable emulator/NAT connections
            tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.ENABLED
        }
        
        val observer = object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState?) {
                Log.d(TAG, "Signaling: $state")
            }
            
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                Log.d(TAG, "🔗 ICE Connection State: $state")
                state?.let { onConnectionStateChange(it) }
            }
            
            override fun onIceConnectionReceivingChange(receiving: Boolean) {
                Log.d(TAG, "🔗 ICE Receiving: $receiving")
            }
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {
                Log.d(TAG, "🔗 ICE Gathering: $state")
            }
            
            override fun onIceCandidate(candidate: IceCandidate?) {
                // CRITICAL: NEVER let exceptions escape JNI callbacks - it destabilizes the bridge
                try {
                    if (candidate == null) {
                        Log.w(TAG, "onIceCandidate: candidate is null")
                        return
                    }
                    Log.d(TAG, "New ICE candidate")
                    iceCandidateListener(candidate)
                } catch (e: Exception) {
                    // Swallow error to prevent native crash (JNI bridge must stay stable)
                    Log.e(TAG, "⚠️ Error in onIceCandidate (swallowed to prevent crash)", e)
                }
            }
            
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
            
            override fun onAddStream(stream: MediaStream?) {
                Log.d(TAG, "Remote stream added")
                stream?.let {
                    mainHandler.post {
                        it.videoTracks.firstOrNull()?.let { track ->
                            remoteRenderer?.let { renderer -> track.addSink(renderer) }
                        }
                        onRemoteStream(it)
                    }
                }
            }
            
            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(channel: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                Log.d(TAG, "Track added")
                receiver?.track()?.let { track ->
                    if (track is VideoTrack) {
                        mainHandler.post {
                            remoteRenderer?.let { track.addSink(it) }
                        }
                    }
                }
            }
        }
        
        peerConnection = factory.createPeerConnection(config, observer)
        
        // Add local tracks
        localAudioTrack?.let { peerConnection?.addTrack(it, listOf("stream")) }
        localVideoTrack?.let { peerConnection?.addTrack(it, listOf("stream")) }
        
        Log.d(TAG, "✅ PeerConnection created")
    }
    
    /**
     * Create SDP offer.
     */
    fun createOffer(callback: (SessionDescription) -> Unit) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
        }
        
        peerConnection?.createOffer(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                sdp?.let { offer ->
                    Log.d(TAG, "Offer created, setting local description...")
                    // CRITICAL: Wait for setLocalDescription to complete before callback
                    peerConnection?.setLocalDescription(object : SdpObserver {
                        override fun onSetSuccess() {
                            Log.d(TAG, "✅ Local description set, now sending offer")
                            callback(offer)
                        }
                        override fun onSetFailure(error: String?) {
                            Log.e(TAG, "Set local description failed: $error")
                        }
                        override fun onCreateSuccess(sdp: SessionDescription?) {}
                        override fun onCreateFailure(error: String?) {}
                    }, offer)
                }
            }
            override fun onSetSuccess() {}
            override fun onCreateFailure(error: String?) {
                Log.e(TAG, "Create offer failed: $error")
            }
            override fun onSetFailure(error: String?) {}
        }, constraints)
    }
    
    /**
     * Create SDP answer.
     */
    fun createAnswer(callback: (SessionDescription) -> Unit) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
        }
        
        peerConnection?.createAnswer(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                sdp?.let { answer ->
                    Log.d(TAG, "Answer created, setting local description...")
                    // CRITICAL: Wait for setLocalDescription to complete before callback
                    peerConnection?.setLocalDescription(object : SdpObserver {
                        override fun onSetSuccess() {
                            Log.d(TAG, "✅ Local description set, now sending answer")
                            callback(answer)
                        }
                        override fun onSetFailure(error: String?) {
                            Log.e(TAG, "Set local description failed: $error")
                        }
                        override fun onCreateSuccess(sdp: SessionDescription?) {}
                        override fun onCreateFailure(error: String?) {}
                    }, answer)
                }
            }
            override fun onSetSuccess() {}
            override fun onCreateFailure(error: String?) {
                Log.e(TAG, "Create answer failed: $error")
            }
            override fun onSetFailure(error: String?) {}
        }, constraints)
    }
    
    /**
     * Set remote SDP.
     */
    fun setRemoteDescription(sdp: SessionDescription, onSuccess: () -> Unit = {}) {
        peerConnection?.setRemoteDescription(object : SdpObserver {
            override fun onSetSuccess() {
                Log.d(TAG, "Remote description set")
                onSuccess()
            }
            override fun onSetFailure(error: String?) {
                Log.e(TAG, "Set remote description failed: $error")
            }
            override fun onCreateSuccess(sdp: SessionDescription?) {}
            override fun onCreateFailure(error: String?) {}
        }, sdp)
    }
    
    /**
     * Add ICE candidate from remote peer.
     */
    fun addIceCandidate(candidate: IceCandidate) {
        Log.d(TAG, "🔗 Adding remote ICE candidate: ${candidate.sdpMid}")
        peerConnection?.addIceCandidate(candidate)
    }
    
    fun toggleMute(): Boolean {
        isMuted = !isMuted
        localAudioTrack?.setEnabled(!isMuted)
        return isMuted
    }
    
    fun toggleCamera(): Boolean {
        isCameraEnabled = !isCameraEnabled
        localVideoTrack?.setEnabled(isCameraEnabled)
        return isCameraEnabled
    }
    
    fun switchCamera() {
        videoCapturer?.switchCamera(null)
        isFrontCamera = !isFrontCamera
        localRenderer?.setMirror(isFrontCamera)
    }
    
    /**
     * Cleanup resources.
     */
    fun release() {
        mainHandler.post {
            try {
                videoCapturer?.stopCapture()
                videoCapturer?.dispose()
                
                localVideoTrack?.dispose()
                localAudioTrack?.dispose()
                localVideoSource?.dispose()
                localAudioSource?.dispose()
                
                surfaceTextureHelper?.dispose()
                
                peerConnection?.close()
                peerConnection?.dispose()
                
                // DON'T release renderers - Compose manages AndroidView lifecycle
                // Releasing them here can cause crashes on recomposition
                // localRenderer?.release()
                // remoteRenderer?.release()
                localRenderer = null
                remoteRenderer = null
                
                peerConnectionFactory?.dispose()
                eglBase?.release()
                
                isInitialized = false
                Log.d(TAG, "✅ WebRTC released")
            } catch (e: Exception) {
                Log.e(TAG, "Error releasing", e)
            }
        }
    }
    
    private class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) {}
    }
}
