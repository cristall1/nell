package com.nell.chat.feature.chat.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nell.chat.core.ui.theme.AppTheme
import com.nell.chat.core.util.TimeUtil
import com.nell.chat.feature.chat.domain.model.Message
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun VoiceMessageBubble(
    message: Message,
    isPlaying: Boolean,
    progress: Float, // 0f to 1f
    onPlayPauseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val maxWidth = screenWidth * 0.7f
    
    val bubbleColor = if (message.isOwn) AppTheme.bubbleOwn() else AppTheme.bubbleOther()
    val textColor = if (message.isOwn) AppTheme.bubbleTextOwn() else AppTheme.bubbleTextOther()
    val timeColor = if (message.isOwn) AppTheme.bubbleTimeOwn() else AppTheme.bubbleTimeOther()
    
    val bubbleShape = if (message.isOwn) {
        RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
    } else {
        RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)
    }
    
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isOwn) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = 180.dp, max = maxWidth)
                .clip(bubbleShape)
                .background(bubbleColor)
                .padding(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Play/Pause button
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable { onPlayPauseClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Пауза" else "Воспроизвести",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                
                Spacer(modifier = Modifier.width(8.dp))
                
                Column(modifier = Modifier.weight(1f)) {
                    // Waveform visualization
                    WaveformVisualizer(
                        isPlaying = isPlaying,
                        progress = progress,
                        color = textColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                    )
                    
                    // Duration
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDuration(message.audioDuration),
                            style = MaterialTheme.typography.labelSmall,
                            color = timeColor,
                            fontSize = 11.sp
                        )
                        Text(
                            text = TimeUtil.formatMessageTime(message.timestamp),
                            style = MaterialTheme.typography.labelSmall,
                            color = timeColor,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WaveformVisualizer(
    isPlaying: Boolean,
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    // Generate random waveform bars
    val bars = remember { List(40) { Random.nextFloat() * 0.7f + 0.3f } }
    
    val infiniteTransition = rememberInfiniteTransition(label = "wave")
    val animatedProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "waveProgress"
    )
    
    Canvas(modifier = modifier) {
        val barWidth = size.width / bars.size
        val gap = 2.dp.toPx()
        
        bars.forEachIndexed { index, height ->
            val barProgress = index.toFloat() / bars.size
            val barColor = if (barProgress <= progress) {
                color
            } else {
                color.copy(alpha = 0.4f)
            }
            
            val animatedHeight = if (isPlaying && barProgress <= progress) {
                val wave = sin((index + animatedProgress * 10) * 0.5f).toFloat()
                height * (0.8f + wave * 0.2f)
            } else {
                height
            }
            
            val barHeight = size.height * animatedHeight
            val left = index * barWidth + gap / 2
            val top = (size.height - barHeight) / 2
            
            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, top),
                size = androidx.compose.ui.geometry.Size(barWidth - gap, barHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
            )
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    val seconds = (durationMs / 1000) % 60
    val minutes = (durationMs / 1000) / 60
    return "%d:%02d".format(minutes, seconds)
}
