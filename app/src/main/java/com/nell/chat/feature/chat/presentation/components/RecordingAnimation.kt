package com.nell.chat.feature.chat.presentation.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Voice recording animation with wave visualization
 */
@Composable
fun VoiceRecordingAnimation(
    amplitude: Float, // 0f to 1f
    duration: Long,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "recording")
    
    // Pulsing red dot
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    
    // Wave phase animation
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2 * PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Red recording indicator
        Box(
            modifier = Modifier
                .size((12 * pulseScale).dp)
                .clip(CircleShape)
                .background(Color(0xFFE53935))
        )
        
        Spacer(modifier = Modifier.width(12.dp))
        
        // Duration text
        Text(
            text = formatRecordingDuration(duration),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 16.sp
        )
        
        Spacer(modifier = Modifier.width(16.dp))
        
        // Wave visualization
        WaveVisualization(
            amplitude = amplitude,
            phase = wavePhase,
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
        )
        
        Spacer(modifier = Modifier.width(16.dp))
        
        // Slide to cancel hint
        Text(
            text = "← Отмена",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun WaveVisualization(
    amplitude: Float,
    phase: Float,
    modifier: Modifier = Modifier
) {
    val waveColor = MaterialTheme.colorScheme.primary
    
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val centerY = height / 2
        
        // Draw multiple waves with different frequencies
        for (waveIndex in 0..2) {
            val waveAmplitude = (height / 4) * amplitude * (1f - waveIndex * 0.2f)
            val frequency = 0.02f + waveIndex * 0.01f
            val phaseOffset = waveIndex * (PI / 3).toFloat()
            
            val path = Path()
            var firstPoint = true
            
            for (x in 0..width.toInt() step 2) {
                val y = centerY + waveAmplitude * sin(x * frequency + phase + phaseOffset)
                
                if (firstPoint) {
                    path.moveTo(x.toFloat(), y)
                    firstPoint = false
                } else {
                    path.lineTo(x.toFloat(), y)
                }
            }
            
            drawPath(
                path = path,
                color = waveColor.copy(alpha = 0.8f - waveIndex * 0.2f),
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}

/**
 * Bar-style waveform visualization
 */
@Composable
fun BarWaveVisualization(
    amplitude: Float,
    modifier: Modifier = Modifier
) {
    val barCount = 20
    val barAmplitudes = remember { List(barCount) { Random.nextFloat() * 0.5f + 0.5f } }
    
    val infiniteTransition = rememberInfiniteTransition(label = "bars")
    val animatedProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "barAnim"
    )
    
    val primaryColor = MaterialTheme.colorScheme.primary
    
    Canvas(modifier = modifier) {
        val barWidth = size.width / barCount
        val gap = 2.dp.toPx()
        val maxHeight = size.height
        
        for (i in 0 until barCount) {
            val baseHeight = barAmplitudes[i]
            val animatedHeight = baseHeight * amplitude * (0.5f + animatedProgress * 0.5f)
            val barHeight = (maxHeight * animatedHeight).coerceAtLeast(4.dp.toPx())
            
            val left = i * barWidth + gap / 2
            val top = (maxHeight - barHeight) / 2
            
            drawRoundRect(
                color = primaryColor,
                topLeft = Offset(left, top),
                size = androidx.compose.ui.geometry.Size(barWidth - gap, barHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
            )
        }
    }
}

/**
 * Telegram-style recording overlay
 */
@Composable
fun RecordingOverlay(
    isRecording: Boolean,
    amplitude: Float,
    duration: Long,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isRecording) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Cancel button
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE53935).copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Отмена",
                    tint = Color(0xFFE53935),
                    modifier = Modifier.size(24.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(8.dp))
            
            // Wave + Duration
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BarWaveVisualization(
                    amplitude = amplitude,
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                )
                
                Spacer(modifier = Modifier.width(12.dp))
                
                Text(
                    text = formatRecordingDuration(duration),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            
            Spacer(modifier = Modifier.width(8.dp))
            
            // Mic icon (pulsing)
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Запись",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

private fun formatRecordingDuration(durationMs: Long): String {
    val seconds = (durationMs / 1000) % 60
    val minutes = (durationMs / 1000) / 60
    return "%d:%02d".format(minutes, seconds)
}
