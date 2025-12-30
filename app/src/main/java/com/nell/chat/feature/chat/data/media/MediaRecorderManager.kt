package com.nell.chat.feature.chat.data.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File
import java.io.IOException

/**
 * Helper class for recording voice messages
 */
class MediaRecorderManager(private val context: Context) {
    
    companion object {
        private const val TAG = "MediaRecorderManager"
    }
    
    private var mediaRecorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var isRecording = false
    private var startTime = 0L
    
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
            
            mediaRecorder?.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128000)
                setAudioSamplingRate(44100)
                setOutputFile(outputFile?.absolutePath)
                
                prepare()
                start()
            }
            
            isRecording = true
            startTime = System.currentTimeMillis()
            Log.d(TAG, "Recording started: ${outputFile?.absolutePath}")
            
            return outputFile
            
        } catch (e: IOException) {
            Log.e(TAG, "Failed to start recording", e)
            releaseRecorder()
            return null
        } catch (e: IllegalStateException) {
            Log.e(TAG, "MediaRecorder state error", e)
            releaseRecorder()
            return null
        }
    }
    
    fun stopRecording(): RecordingResult? {
        if (!isRecording) {
            Log.w(TAG, "Not recording")
            return null
        }
        
        val duration = System.currentTimeMillis() - startTime
        
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null
            isRecording = false
            
            Log.d(TAG, "Recording stopped. Duration: ${duration}ms")
            
            return outputFile?.let {
                RecordingResult(
                    file = it,
                    duration = duration,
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
        
        // Delete the file
        outputFile?.delete()
        outputFile = null
        
        Log.d(TAG, "Recording cancelled")
    }
    
    fun isRecording(): Boolean = isRecording
    
    fun getRecordingDuration(): Long {
        return if (isRecording) {
            System.currentTimeMillis() - startTime
        } else 0L
    }
    
    fun getAmplitude(): Int {
        return try {
            mediaRecorder?.maxAmplitude ?: 0
        } catch (e: Exception) {
            0
        }
    }
    
    private fun releaseRecorder() {
        try {
            mediaRecorder?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing recorder", e)
        }
        mediaRecorder = null
        isRecording = false
    }
    
    fun release() {
        cancelRecording()
    }
}

data class RecordingResult(
    val file: File,
    val duration: Long,
    val mimeType: String
)
