package com.nell.chat.feature.update

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.nell.chat.core.ui.theme.NellChatColors

/**
 * Dialog prompting user to update the app.
 */
@Composable
fun UpdateDialog(
    updateInfo: AppUpdater.UpdateInfo,
    onDismiss: () -> Unit,
    onUpdate: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isDownloading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var needsPermission by remember { mutableStateOf(!AppUpdater.canInstallPackages(context)) }
    
    // Check install permission when app resumes (after returning from settings)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                needsPermission = !AppUpdater.canInstallPackages(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    
    Dialog(
        onDismissRequest = { 
            if (!updateInfo.isForceUpdate && !isDownloading) {
                onDismiss()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !updateInfo.isForceUpdate && !isDownloading,
            dismissOnClickOutside = !updateInfo.isForceUpdate && !isDownloading
        )
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Icon
                Icon(
                    imageVector = Icons.Default.SystemUpdate,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = NellChatColors.TelegramBlue
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Title
                Text(
                    text = if (updateInfo.isForceUpdate) 
                        "Обязательное обновление" 
                    else 
                        "Доступно обновление",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = Color.Black
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // Version
                Text(
                    text = "Версия ${updateInfo.versionName}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.Gray
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Release notes
                Text(
                    text = updateInfo.releaseNotes,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = Color.DarkGray
                )
                
                // Error message
                errorMessage?.let { error ->
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Red,
                        textAlign = TextAlign.Center
                    )
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Loading or buttons
                if (isDownloading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(48.dp),
                        color = NellChatColors.TelegramBlue
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Скачивание...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray
                    )
                } else if (needsPermission) {
                    // Need to enable install permission
                    Text(
                        text = "Для обновления разрешите установку приложений из этого источника",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = Color.Gray
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            AppUpdater.openInstallSettings(context)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NellChatColors.TelegramBlue
                        )
                    ) {
                        Text("Открыть настройки")
                    }
                } else {
                    // Update button
                    Button(
                        onClick = {
                            isDownloading = true
                            errorMessage = null
                            onUpdate()
                            
                            AppUpdater.downloadAndInstall(
                                context = context,
                                updateInfo = updateInfo,
                                onDownloadComplete = {
                                    isDownloading = false
                                },
                                onError = { error ->
                                    isDownloading = false
                                    errorMessage = error
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NellChatColors.TelegramBlue
                        )
                    ) {
                        Text(
                            text = "Обновить",
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    
                    // Skip button (only for non-force updates)
                    if (!updateInfo.isForceUpdate) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Позже",
                                color = Color.Gray
                            )
                        }
                    }
                }
            }
        }
    }
}
