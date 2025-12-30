package com.nell.chat.feature.chat.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nell.chat.core.ui.theme.AppTheme
import com.nell.chat.core.util.TimeUtil
import com.nell.chat.feature.chat.domain.model.Message

@Composable
fun FileBubble(
    message: Message,
    onDownloadClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val maxWidth = screenWidth * 0.75f
    
    val bubbleColor = if (message.isOwn) AppTheme.bubbleOwn() else AppTheme.bubbleOther()
    val textColor = if (message.isOwn) AppTheme.bubbleTextOwn() else AppTheme.bubbleTextOther()
    val timeColor = if (message.isOwn) AppTheme.bubbleTimeOwn() else AppTheme.bubbleTimeOther()
    
    val bubbleShape = if (message.isOwn) {
        RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
    } else {
        RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)
    }
    
    // Get file info from media URL
    val fileName = message.mediaUrl.substringAfterLast("/").substringBefore("?")
    val fileExtension = fileName.substringAfterLast(".", "").lowercase()
    val fileIcon = getFileIcon(fileExtension)
    val fileColor = getFileColor(fileExtension)
    
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isOwn) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .clip(bubbleShape)
                .background(bubbleColor)
                .clickable { onDownloadClick() }
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // File icon
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(fileColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = fileIcon,
                        contentDescription = null,
                        tint = fileColor,
                        modifier = Modifier.size(28.dp)
                    )
                }
                
                Spacer(modifier = Modifier.width(12.dp))
                
                Column(modifier = Modifier.weight(1f)) {
                    // File name
                    Text(
                        text = fileName.ifBlank { "Файл" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    
                    // File info (extension + time)
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = fileExtension.uppercase().ifBlank { "FILE" },
                            style = MaterialTheme.typography.bodySmall,
                            color = timeColor,
                            fontSize = 11.sp
                        )
                        Text(
                            text = TimeUtil.formatMessageTime(message.timestamp),
                            style = MaterialTheme.typography.bodySmall,
                            color = timeColor,
                            fontSize = 11.sp
                        )
                    }
                }
                
                Spacer(modifier = Modifier.width(8.dp))
                
                // Download button
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = "Скачать",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

private fun getFileIcon(extension: String): ImageVector {
    return when (extension) {
        "pdf" -> Icons.Default.PictureAsPdf
        "doc", "docx", "txt", "rtf" -> Icons.Default.Description
        "zip", "rar", "7z", "tar", "gz" -> Icons.Default.Folder
        else -> Icons.Default.InsertDriveFile
    }
}

private fun getFileColor(extension: String): Color {
    return when (extension) {
        "pdf" -> Color(0xFFE53935) // Red
        "doc", "docx" -> Color(0xFF2196F3) // Blue
        "xls", "xlsx" -> Color(0xFF4CAF50) // Green
        "ppt", "pptx" -> Color(0xFFFF9800) // Orange
        "zip", "rar", "7z" -> Color(0xFF9C27B0) // Purple
        "txt", "rtf" -> Color(0xFF607D8B) // Blue Grey
        else -> Color(0xFF2AABEE) // Telegram Blue
    }
}
