package com.nell.chat.core.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat

object PermissionManager {
    
    val audioPermissions = arrayOf(Manifest.permission.RECORD_AUDIO)
    
    val cameraPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )
    } else {
        arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )
    }
    
    val storagePermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO
        )
    } else {
        arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )
    }
    
    fun hasPermission(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == 
            PackageManager.PERMISSION_GRANTED
    }
    
    fun hasAllPermissions(context: Context, permissions: Array<String>): Boolean {
        return permissions.all { hasPermission(context, it) }
    }
    
    fun hasAudioPermission(context: Context): Boolean {
        return hasAllPermissions(context, audioPermissions)
    }
    
    fun hasCameraPermission(context: Context): Boolean {
        return hasAllPermissions(context, cameraPermissions)
    }
    
    fun hasStoragePermission(context: Context): Boolean {
        return hasAllPermissions(context, storagePermissions)
    }
}

@Composable
fun rememberPermissionState(
    permissions: Array<String>,
    onGranted: () -> Unit = {},
    onDenied: () -> Unit = {}
): PermissionState {
    var allGranted by remember { mutableStateOf(false) }
    
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        allGranted = results.values.all { it }
        if (allGranted) {
            onGranted()
        } else {
            onDenied()
        }
    }
    
    return remember(permissions) {
        PermissionState(
            permissions = permissions,
            isGranted = allGranted,
            launchRequest = { launcher.launch(permissions) }
        )
    }
}

data class PermissionState(
    val permissions: Array<String>,
    val isGranted: Boolean,
    val launchRequest: () -> Unit
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as PermissionState
        return permissions.contentEquals(other.permissions)
    }
    
    override fun hashCode(): Int = permissions.contentHashCode()
}

@Composable
fun RequestAudioPermission(
    onGranted: () -> Unit,
    onDenied: () -> Unit = {}
) {
    val permissionState = rememberPermissionState(
        permissions = PermissionManager.audioPermissions,
        onGranted = onGranted,
        onDenied = onDenied
    )
    
    LaunchedEffect(Unit) {
        permissionState.launchRequest()
    }
}

@Composable
fun RequestCameraPermission(
    onGranted: () -> Unit,
    onDenied: () -> Unit = {}
) {
    val permissionState = rememberPermissionState(
        permissions = PermissionManager.cameraPermissions,
        onGranted = onGranted,
        onDenied = onDenied
    )
    
    LaunchedEffect(Unit) {
        permissionState.launchRequest()
    }
}
