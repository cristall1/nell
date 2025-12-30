package com.nell.chat.feature.chat.data.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

/**
 * Audio Recorder with amplitude callback for waveform visualization
 */
class AudioRecorder(private val context: Context) {
    
    companion object {
        private const val TAG = "AudioRecorder"
        private const val AMPLITUDE_UPDATE_INTERVAL = 50L // 50ms for smooth animation
        private const val MAX_AMPLITUDE = 32767f // MediaRecorder max amplitude
    }
    
    private var mediaRecorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var amplitudeJob: Job? = null
    private var isRecording = false
    private var startTime = 0L
    
    private val _recordingState = MutableStateFlow(RecordingState.IDLE)
    val recordingState: StateFlow<RecordingState> = _recordingState.asStateFlow()
    
    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()
    
    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()
    
    fun startRecording(): File? {
        if (isRecording) {
            Log.w(TAG, "Already recording")
            return null
        }
        
        try {
            // Create output file
            val cacheDir = context.cacheDir
            outputFile = File(cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            
            mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            
            // Check if running on emulator
            val isEmulator = Build.FINGERPRINT.contains("generic") ||
                    Build.FINGERPRINT.contains("emulator") ||
                    Build.MODEL.contains("sdk") ||
                    Build.MODEL.contains("Emulator") ||
                    Build.HARDWARE.contains("goldfish") ||
                    Build.HARDWARE.contains("ranchu")
            
            mediaRecorder?.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                // Lower settings for emulator stability
                if (isEmulator) {
                    setAudioEncodingBitRate(64000)
                    setAudioSamplingRate(22050)
                    Log.d(TAG, "Using emulator audio settings")
                } else {
                    setAudioEncodingBitRate(128000)
                    setAudioSamplingRate(44100)
                }
                setOutputFile(outputFile?.absolutePath)
                
                prepare()
                start()
            }
            
            isRecording = true
            startTime = System.currentTimeMillis()
            _recordingState.value = RecordingState.RECORDING
            
            // Start amplitude monitoring
            startAmplitudeMonitoring()
            
            Log.d(TAG, "Recording started: ${outputFile?.absolutePath}")
            return outputFile
            
        } catch (e: IOException) {
            Log.e(TAG, "Failed to start recording (IO)", e)
            releaseRecorder()
            return null
        } catch (e: IllegalStateException) {
            Log.e(TAG, "MediaRecorder state error", e)
            releaseRecorder()
            return null
        } catch (e: SecurityException) {
            Log.e(TAG, "No permission to record audio", e)
            releaseRecorder()
            return null
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error starting recording", e)
            releaseRecorder()
            return null
        }
    }
    
    private fun startAmplitudeMonitoring() {
        amplitudeJob = CoroutineScope(Dispatchers.Default).launch {
            while (isActive && isRecording) {
                try {
                    val amp = mediaRecorder?.maxAmplitude ?: 0
                    // Normalize to 0-1 range with smoothing
                    val normalized = (amp / MAX_AMPLITUDE).coerceIn(0f, 1f)
                    _amplitude.value = normalized
                    
                    // Update duration
                    _duration.value = System.currentTimeMillis() - startTime
                    
                } catch (e: Exception) {
                    _amplitude.value = 0f
                }
                delay(AMPLITUDE_UPDATE_INTERVAL)
            }
        }
    }
    
    fun stopRecording(): AudioRecordingResult? {
        if (!isRecording) {
            Log.w(TAG, "Not recording")
            return null
        }
        
        val recordingDuration = System.currentTimeMillis() - startTime
        
        // Stop amplitude monitoring
        amplitudeJob?.cancel()
        amplitudeJob = null
        _amplitude.value = 0f
        
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null
            isRecording = false
            _recordingState.value = RecordingState.IDLE
            
            Log.d(TAG, "Recording stopped. Duration: ${recordingDuration}ms")
            
            // Check minimum duration (500ms)
            if (recordingDuration < 500) {
                outputFile?.delete()
                return null
            }
            
            return outputFile?.let {
                AudioRecordingResult(
                    file = it,
                    duration = recordingDuration,
                    mimeType = "audio/mp4"
                )
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Failed to stop recording", e)
            releaseRecorder()
            return null
        }
    }
    
    fun cancelRecording() {
        if (!isRecording) return
        
        amplitudeJob?.cancel()
        amplitudeJob = null
        _amplitude.value = 0f
        
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error canceling recording", e)
        }
        
        mediaRecorder = null
        isRecording = false
        _recordingState.value = RecordingState.CANCELLED
        
        // Delete the file
        outputFile?.delete()
        outputFile = null
        
        _recordingState.value = RecordingState.IDLE
        Log.d(TAG, "Recording cancelled")
    }
    
    fun isRecording(): Boolean = isRecording
    
    fun getCurrentDuration(): Long = _duration.value
    
    private fun releaseRecorder() {
        amplitudeJob?.cancel()
        try {
            mediaRecorder?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing recorder", e)
        }
        mediaRecorder = null
        isRecording = false
        _recordingState.value = RecordingState.IDLE
        _amplitude.value = 0f
    }
    
    fun release() {
        cancelRecording()
    }
}

data class AudioRecordingResult(
    val file: File,
    val duration: Long,
    val mimeType: String
)

enum class RecordingState {
    IDLE,
    RECORDING,
    CANCELLED
}
