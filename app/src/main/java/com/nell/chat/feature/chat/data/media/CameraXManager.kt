package com.nell.chat.feature.chat.data.media

import android.content.Context
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Helper class for recording video circles with CameraX
 */
class CameraXManager(private val context: Context) {
    
    companion object {
        private const val TAG = "CameraXManager"
    }
    
    private var cameraProvider: ProcessCameraProvider? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    
    private var outputFile: File? = null
    private var isRecording = false
    private var startTime = 0L
    
    fun initialize(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        useFrontCamera: Boolean = true,
        onReady: () -> Unit
    ) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        
        cameraProviderFuture.addListener({
            try {
                cameraProvider = cameraProviderFuture.get()
                
                // Preview
                val preview = Preview.Builder()
                    .build()
                    .also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                
                // Video capture
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(Quality.HD))
                    .build()
                
                videoCapture = VideoCapture.withOutput(recorder)
                
                // Select camera
                val cameraSelector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                
                // Unbind and rebind
                cameraProvider?.unbindAll()
                cameraProvider?.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    videoCapture
                )
                
                onReady()
                Log.d(TAG, "Camera initialized")
                
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize camera", e)
            }
        }, ContextCompat.getMainExecutor(context))
    }
    
    fun startRecording(onComplete: (VideoRecordingResult?) -> Unit): Boolean {
        if (isRecording) {
            Log.w(TAG, "Already recording")
            return false
        }
        
        val capture = videoCapture ?: run {
            Log.e(TAG, "VideoCapture not initialized")
            return false
        }
        
        try {
            // Create output file
            val cacheDir = context.cacheDir
            outputFile = File(cacheDir, "video_${System.currentTimeMillis()}.mp4")
            
            val outputOptions = FileOutputOptions.Builder(outputFile!!).build()
            
            recording = capture.output
                .prepareRecording(context, outputOptions)
                .withAudioEnabled()
                .start(ContextCompat.getMainExecutor(context)) { event ->
                    when (event) {
                        is VideoRecordEvent.Start -> {
                            isRecording = true
                            startTime = System.currentTimeMillis()
                            Log.d(TAG, "Recording started")
                        }
                        is VideoRecordEvent.Finalize -> {
                            isRecording = false
                            val duration = System.currentTimeMillis() - startTime
                            
                            if (event.hasError()) {
                                Log.e(TAG, "Recording error: ${event.error}")
                                outputFile?.delete()
                                onComplete(null)
                            } else {
                                Log.d(TAG, "Recording complete: ${outputFile?.absolutePath}")
                                onComplete(
                                    VideoRecordingResult(
                                        file = outputFile!!,
                                        duration = duration,
                                        mimeType = "video/mp4"
                                    )
                                )
                            }
                        }
                    }
                }
            
            return true
            
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            return false
        }
    }
    
    fun stopRecording() {
        recording?.stop()
        recording = null
    }
    
    fun cancelRecording() {
        recording?.stop()
        recording = null
        outputFile?.delete()
        outputFile = null
    }
    
    fun isRecording(): Boolean = isRecording
    
    fun getRecordingDuration(): Long {
        return if (isRecording) {
            System.currentTimeMillis() - startTime
        } else 0L
    }
    
    fun switchCamera(lifecycleOwner: LifecycleOwner, previewView: PreviewView, useFrontCamera: Boolean) {
        initialize(lifecycleOwner, previewView, useFrontCamera) {}
    }
    
    fun release() {
        cancelRecording()
        cameraProvider?.unbindAll()
        cameraExecutor.shutdown()
    }
}

data class VideoRecordingResult(
    val file: File,
    val duration: Long,
    val mimeType: String
)
