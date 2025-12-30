package com.nell.chat.feature.chat.presentation.components

import android.Manifest
import android.content.pm.PackageManager
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.view.PreviewView
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executor

/**
 * Video Circle Recording overlay - Telegram-style circular video messaging
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun VideoCircleRecordingOverlay(
    isVisible: Boolean,
    onDismiss: () -> Unit,
    onVideoRecorded: (File, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    
    var isRecording by remember { mutableStateOf(false) }
    var recordingDuration by remember { mutableStateOf(0L) }
    var recordedFile by remember { mutableStateOf<File?>(null) }
    var showPreview by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(true) }
    
    // Camera permissions
    var hasCameraPermission by remember { mutableStateOf(false) }
    var hasAudioPermission by remember { mutableStateOf(false) }
    
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasCameraPermission = permissions[Manifest.permission.CAMERA] ?: false
        hasAudioPermission = permissions[Manifest.permission.RECORD_AUDIO] ?: false
    }
    
    // Check permissions on start
    LaunchedEffect(isVisible) {
        if (isVisible) {
            hasCameraPermission = ContextCompat.checkSelfPermission(
                context, Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            
            hasAudioPermission = ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            
            if (!hasCameraPermission || !hasAudioPermission) {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.CAMERA,
                        Manifest.permission.RECORD_AUDIO
                    )
                )
            }
        }
    }
    
    // Timer for recording duration
    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingDuration = 0L
            while (isRecording) {
                delay(100)
                recordingDuration += 100
                // Max 60 seconds
                if (recordingDuration >= 60_000) {
                    isRecording = false
                }
            }
        }
    }
    
    // Camera X setup
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    
    if (isVisible) {
        Dialog(
            onDismissRequest = { 
                if (!isRecording) {
                    onDismiss()
                }
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = !isRecording,
                dismissOnClickOutside = !isRecording
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.9f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Title
                    if (!showPreview) {
                        Text(
                            text = if (isRecording) "Идёт запись..." else "Видео кружок",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(bottom = 24.dp)
                        )
                    }
                    
                    // Preview area or recorded video
                    Box(
                        modifier = Modifier
                            .size(280.dp)
                            .clip(CircleShape)
                            .background(Color.DarkGray)
                            .border(
                                width = if (isRecording) 4.dp else 2.dp,
                                brush = if (isRecording) {
                                    Brush.sweepGradient(
                                        listOf(Color.Red, Color.Red.copy(alpha = 0.5f), Color.Red)
                                    )
                                } else {
                                    Brush.linearGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.3f),
                                            Color.White.copy(alpha = 0.3f)
                                        )
                                    )
                                },
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (hasCameraPermission && hasAudioPermission) {
                            // Camera preview
                            AndroidView(
                                factory = { ctx ->
                                    PreviewView(ctx).apply {
                                        scaleType = PreviewView.ScaleType.FILL_CENTER
                                        layoutParams = FrameLayout.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        previewView = this
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                            
                            // Setup camera
                            LaunchedEffect(useFrontCamera) {
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                                cameraProviderFuture.addListener({
                                    val provider = cameraProviderFuture.get()
                                    cameraProvider = provider
                                    
                                    val preview = Preview.Builder().build()
                                    preview.setSurfaceProvider(previewView?.surfaceProvider)
                                    
                                    val recorder = Recorder.Builder()
                                        .setQualitySelector(QualitySelector.from(Quality.HD))
                                        .build()
                                    videoCapture = VideoCapture.withOutput(recorder)
                                    
                                    val cameraSelector = if (useFrontCamera) {
                                        CameraSelector.DEFAULT_FRONT_CAMERA
                                    } else {
                                        CameraSelector.DEFAULT_BACK_CAMERA
                                    }
                                    
                                    try {
                                        provider.unbindAll()
                                        provider.bindToLifecycle(
                                            lifecycleOwner,
                                            cameraSelector,
                                            preview,
                                            videoCapture
                                        )
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                    }
                                }, ContextCompat.getMainExecutor(context))
                            }
                            
                            // Recording indicator
                            if (isRecording) {
                                val pulseScale by rememberInfiniteTransition(label = "pulse").animateFloat(
                                    initialValue = 1f,
                                    targetValue = 1.3f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(500),
                                        repeatMode = RepeatMode.Reverse
                                    ),
                                    label = "pulseScale"
                                )
                                
                                // Recording overlay
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Red.copy(alpha = 0.1f))
                                )
                                
                                // Red dot indicator
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(16.dp)
                                        .scale(pulseScale)
                                        .size(16.dp)
                                        .background(Color.Red, CircleShape)
                                )
                            }
                        } else {
                            // No permission
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.5f),
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Требуется доступ к камере",
                                    color = Color.White.copy(alpha = 0.7f),
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                    
                    // Duration display
                    if (isRecording || recordingDuration > 0) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = formatDuration(recordingDuration),
                            color = if (isRecording) Color.Red else Color.White,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(32.dp))
                    
                    // Controls
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isRecording) {
                            // Close button
                            IconButton(
                                onClick = { 
                                    recordedFile?.delete()
                                    onDismiss() 
                                },
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(
                                        Color.White.copy(alpha = 0.1f),
                                        CircleShape
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Закрыть",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            
                            // Record button
                            Box(
                                modifier = Modifier
                                    .size(80.dp)
                                    .clip(CircleShape)
                                    .background(Color.Red)
                                    .clickable {
                                        if (hasCameraPermission && hasAudioPermission) {
                                            // Start recording
                                            val dateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
                                            val fileName = "VIDEO_CIRCLE_${dateFormat.format(Date())}.mp4"
                                            val outputFile = File(context.cacheDir, fileName)
                                            recordedFile = outputFile
                                            
                                            val outputOptions = FileOutputOptions.Builder(outputFile).build()
                                            
                                            recording = videoCapture?.output
                                                ?.prepareRecording(context, outputOptions)
                                                ?.withAudioEnabled()
                                                ?.start(ContextCompat.getMainExecutor(context)) { event ->
                                                    when (event) {
                                                        is VideoRecordEvent.Finalize -> {
                                                            if (!event.hasError()) {
                                                                // Recording completed
                                                            }
                                                        }
                                                    }
                                                }
                                            
                                            isRecording = true
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = "Записать",
                                    tint = Color.White,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                            
                            // Switch camera button
                            IconButton(
                                onClick = { useFrontCamera = !useFrontCamera },
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(
                                        Color.White.copy(alpha = 0.1f),
                                        CircleShape
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Cameraswitch,
                                    contentDescription = "Переключить камеру",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        } else {
                            // Stop recording button
                            Box(
                                modifier = Modifier
                                    .size(80.dp)
                                    .clip(CircleShape)
                                    .background(Color.Red)
                                    .clickable {
                                        recording?.stop()
                                        isRecording = false
                                        showPreview = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                // Stop square
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .background(Color.White, RoundedCornerShape(4.dp))
                                )
                            }
                        }
                    }
                    
                    // Send/Cancel after recording
                    if (showPreview && recordedFile != null) {
                        Spacer(modifier = Modifier.height(24.dp))
                        
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(24.dp)
                        ) {
                            // Delete button
                            IconButton(
                                onClick = {
                                    recordedFile?.delete()
                                    recordedFile = null
                                    showPreview = false
                                    recordingDuration = 0
                                },
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(
                                        Color(0xFFE53935).copy(alpha = 0.2f),
                                        CircleShape
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Удалить",
                                    tint = Color(0xFFE53935),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            
                            // Send button
                            IconButton(
                                onClick = {
                                    recordedFile?.let { file ->
                                        onVideoRecorded(file, recordingDuration)
                                    }
                                    showPreview = false
                                    recordingDuration = 0
                                    recordedFile = null
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(
                                        MaterialTheme.colorScheme.primary,
                                        CircleShape
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Отправить",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    
    // Cleanup on dismiss
    DisposableEffect(isVisible) {
        onDispose {
            if (!isVisible) {
                recording?.stop()
                cameraProvider?.unbindAll()
            }
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    val seconds = (durationMs / 1000) % 60
    val minutes = (durationMs / 1000) / 60
    return "%d:%02d".format(minutes, seconds)
}
