package com.nell.chat.feature.chat.data.media

import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.MediaRecorder
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Surface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Video recorder for video circle messages (like Telegram)
 */
class VideoRecorder(private val context: Context) {
    
    companion object {
        private const val TAG = "VideoRecorder"
        private const val MAX_DURATION_MS = 60_000 // 60 seconds max
    }
    
    private var mediaRecorder: MediaRecorder? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var outputFile: File? = null
    
    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null
    
    private var previewSurface: Surface? = null
    private var recordingSurface: Surface? = null
    
    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording
    
    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration
    
    private var recordingStartTime = 0L
    
    /**
     * Start recording video
     * @param surface Preview surface for camera
     * @param useFrontCamera Whether to use front camera
     */
    fun startRecording(surface: Surface?, useFrontCamera: Boolean = true): Boolean {
        try {
            if (_isRecording.value) {
                Log.w(TAG, "Already recording")
                return false
            }
            
            startBackgroundThread()
            
            // Create output file
            val dateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
            val fileName = "VIDEO_${dateFormat.format(Date())}.mp4"
            outputFile = File(context.cacheDir, fileName)
            
            // Setup MediaRecorder
            mediaRecorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setOutputFile(outputFile?.absolutePath)
                setVideoEncodingBitRate(2_000_000) // 2 Mbps
                setVideoFrameRate(30)
                setVideoSize(480, 480) // Square for video circle
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setMaxDuration(MAX_DURATION_MS)
                setOnInfoListener { _, what, _ ->
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                        stopRecording()
                    }
                }
                prepare()
            }
            
            recordingSurface = mediaRecorder?.surface
            previewSurface = surface
            
            // Open camera
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = getCameraId(cameraManager, useFrontCamera)
            
            cameraManager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    cameraDevice = camera
                    createCaptureSession(camera)
                }
                
                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    cameraDevice = null
                }
                
                override fun onError(camera: CameraDevice, error: Int) {
                    Log.e(TAG, "Camera error: $error")
                    camera.close()
                    cameraDevice = null
                }
            }, backgroundHandler)
            
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error starting recording", e)
            cleanup()
            return false
        }
    }
    
    private fun createCaptureSession(camera: CameraDevice) {
        try {
            val surfaces = mutableListOf<Surface>()
            recordingSurface?.let { surfaces.add(it) }
            previewSurface?.let { surfaces.add(it) }
            
            camera.createCaptureSession(surfaces, object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    captureSession = session
                    
                    val captureRequest = camera.createCaptureRequest(CameraDevice.TEMPLATE_RECORD).apply {
                        recordingSurface?.let { addTarget(it) }
                        previewSurface?.let { addTarget(it) }
                        set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                    }.build()
                    
                    session.setRepeatingRequest(captureRequest, null, backgroundHandler)
                    
                    // Start recording
                    mediaRecorder?.start()
                    recordingStartTime = System.currentTimeMillis()
                    _isRecording.value = true
                    
                    // Update duration
                    backgroundHandler?.post(object : Runnable {
                        override fun run() {
                            if (_isRecording.value) {
                                _duration.value = System.currentTimeMillis() - recordingStartTime
                                backgroundHandler?.postDelayed(this, 100)
                            }
                        }
                    })
                }
                
                override fun onConfigureFailed(session: CameraCaptureSession) {
                    Log.e(TAG, "Capture session configuration failed")
                    cleanup()
                }
            }, backgroundHandler)
        } catch (e: Exception) {
            Log.e(TAG, "Error creating capture session", e)
            cleanup()
        }
    }
    
    /**
     * Stop recording and return the recorded file
     */
    fun stopRecording(): VideoRecordingResult? {
        if (!_isRecording.value) {
            return null
        }
        
        try {
            val duration = _duration.value
            
            captureSession?.stopRepeating()
            captureSession?.abortCaptures()
            
            mediaRecorder?.stop()
            mediaRecorder?.reset()
            
            _isRecording.value = false
            _duration.value = 0
            
            cleanup()
            
            return outputFile?.let { file ->
                if (file.exists() && file.length() > 0) {
                    VideoRecordingResult(file, duration, "video/mp4")
                } else null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping recording", e)
            cleanup()
            return null
        }
    }
    
    /**
     * Cancel recording and delete the file
     */
    fun cancelRecording() {
        if (!_isRecording.value) {
            return
        }
        
        try {
            captureSession?.stopRepeating()
            captureSession?.abortCaptures()
            
            mediaRecorder?.stop()
            mediaRecorder?.reset()
        } catch (e: Exception) {
            // Ignore errors during cancel
        }
        
        _isRecording.value = false
        _duration.value = 0
        
        outputFile?.delete()
        outputFile = null
        
        cleanup()
    }
    
    private fun getCameraId(manager: CameraManager, useFrontCamera: Boolean): String {
        val facing = if (useFrontCamera) {
            CameraCharacteristics.LENS_FACING_FRONT
        } else {
            CameraCharacteristics.LENS_FACING_BACK
        }
        
        return manager.cameraIdList.firstOrNull { id ->
            manager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.LENS_FACING) == facing
        } ?: manager.cameraIdList.first()
    }
    
    private fun startBackgroundThread() {
        backgroundThread = HandlerThread("VideoRecorder").also { it.start() }
        backgroundHandler = Handler(backgroundThread!!.looper)
    }
    
    private fun stopBackgroundThread() {
        backgroundThread?.quitSafely()
        try {
            backgroundThread?.join()
        } catch (e: InterruptedException) {
            // Ignore
        }
        backgroundThread = null
        backgroundHandler = null
    }
    
    private fun cleanup() {
        captureSession?.close()
        captureSession = null
        
        cameraDevice?.close()
        cameraDevice = null
        
        mediaRecorder?.release()
        mediaRecorder = null
        
        stopBackgroundThread()
    }
    
    fun release() {
        cancelRecording()
        cleanup()
    }
}

