package com.nell.chat.feature.chat.presentation.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.nell.chat.core.ui.theme.TelegramColors
import com.nell.chat.feature.chat.data.media.AudioRecorder
import java.io.File

enum class RecordMode {
    VOICE, VIDEO
}

/**
 * Voice/Video recording button with improved UI
 * - Tap when no text: toggle Voice/Video mode
 * - Tap when text: send message
 * - Long press: start recording
 */
@Composable
fun VoiceRecordingButton(
    hasText: Boolean,
    isSending: Boolean,
    isDark: Boolean,
    recordMode: RecordMode,
    onRecordModeChange: (RecordMode) -> Unit,
    onSendClick: () -> Unit,
    onVoiceRecorded: (File, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    
    // Audio recorder
    val audioRecorder = remember { AudioRecorder(context) }
    val amplitude by audioRecorder.amplitude.collectAsState()
    val duration by audioRecorder.duration.collectAsState()
    
    // UI state
    var isRecording by remember { mutableStateOf(false) }
    var hasAudioPermission by remember { mutableStateOf(false) }
    var hasCameraPermission by remember { mutableStateOf(false) }
    
    // Permission launcher for audio
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted && !isRecording) {
            audioRecorder.startRecording()
            isRecording = true
        }
    }
    
    // Check initial permission
    LaunchedEffect(Unit) {
        hasAudioPermission = ContextCompat.checkSelfPermission(
            context, 
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        
        hasCameraPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }
    
    // Cleanup
    DisposableEffect(Unit) {
        onDispose {
            audioRecorder.release()
        }
    }
    
    val buttonScale by animateFloatAsState(
        targetValue = when {
            isRecording -> 1.2f
            else -> 1f
        },
        animationSpec = tween(150),
        label = "buttonScale"
    )
    
    // Recording bar overlay - shows above the input field
    AnimatedVisibility(
        visible = isRecording,
        enter = fadeIn() + slideInVertically { it },
        exit = fadeOut() + slideOutVertically { it }
    ) {
        RecordingOverlay(
            amplitude = amplitude,
            duration = duration,
            isVideoMode = recordMode == RecordMode.VIDEO,
            onCancel = {
                audioRecorder.cancelRecording()
                isRecording = false
            },
            onSend = {
                val result = audioRecorder.stopRecording()
                result?.let { 
                    onVoiceRecorded(it.file, it.duration)
                }
                isRecording = false
            }
        )
    }
    
    // Main button
    Box(
        modifier = modifier
            .size(48.dp)
            .scale(buttonScale)
            .clip(CircleShape)
            .background(
                when {
                    isRecording -> Color(0xFFE53935) // Red when recording
                    hasText && !isSending -> MaterialTheme.colorScheme.primary
                    else -> Color.Transparent
                }
            )
            .then(
                if (!hasText && !isRecording) {
                    Modifier.border(
                        width = 1.5.dp,
                        color = if (isDark) Color.White.copy(alpha = 0.3f) else Color.Gray.copy(alpha = 0.3f),
                        shape = CircleShape
                    )
                } else Modifier
            )
            .pointerInput(hasText, isSending, hasAudioPermission, isRecording) {
                detectTapGestures(
                    onTap = {
                        when {
                            isSending -> { /* ignore */ }
                            isRecording -> {
                                // Tap to stop and send
                                val result = audioRecorder.stopRecording()
                                result?.let { 
                                    onVoiceRecorded(it.file, it.duration)
                                }
                                isRecording = false
                            }
                            hasText -> {
                                // Send text message
                                onSendClick()
                            }
                            else -> {
                                // Toggle voice/video mode
                                onRecordModeChange(
                                    if (recordMode == RecordMode.VOICE) RecordMode.VIDEO 
                                    else RecordMode.VOICE
                                )
                            }
                        }
                    },
                    onLongPress = {
                        if (!hasText && !isSending && !isRecording) {
                            if (!hasAudioPermission) {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                // Start audio recording - check if it actually started
                                val file = audioRecorder.startRecording()
                                if (file != null) {
                                    isRecording = true
                                }
                            }
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        when {
            isSending -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            hasText -> {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Отправить",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            isRecording -> {
                // Pulsing dot when recording
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(Color.White, CircleShape)
                )
            }
            else -> {
                // Mic or Video icon based on mode
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = when (recordMode) {
                            RecordMode.VOICE -> Icons.Outlined.Mic
                            RecordMode.VIDEO -> Icons.Outlined.Videocam
                        },
                        contentDescription = when (recordMode) {
                            RecordMode.VOICE -> "Голосовое (зажмите)"
                            RecordMode.VIDEO -> "Видео (зажмите)"
                        },
                        tint = if (isDark) TelegramColors.Dark.TextSecondary else Color(0xFF5C6BC0),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

/**
 * Recording overlay with waveform, timer and controls
 */
@Composable
private fun RecordingOverlay(
    amplitude: Float,
    duration: Long,
    isVideoMode: Boolean,
    onCancel: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface,
                RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
            )
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Cancel button
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE53935).copy(alpha = 0.15f))
                    .clickable { onCancel() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Отмена",
                    tint = Color(0xFFE53935),
                    modifier = Modifier.size(24.dp)
                )
            }
            
            // Center: Waveform + Duration
            Row(
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                // Recording indicator (pulsing dot)
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE53935))
                )
                
                Spacer(modifier = Modifier.width(12.dp))
                
                // Waveform visualization
                BarWaveVisualization(
                    amplitude = amplitude,
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                )
                
                Spacer(modifier = Modifier.width(12.dp))
                
                // Duration
                Column(
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = formatDuration(duration),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isVideoMode) "📹 Видео" else "🎤 Аудио",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
            }
            
            // Send button
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable { onSend() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Отправить",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    val seconds = (durationMs / 1000) % 60
    val minutes = (durationMs / 1000) / 60
    return "%d:%02d".format(minutes, seconds)
}
