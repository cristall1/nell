package com.nell.chat.feature.update

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.Log
import androidx.core.content.FileProvider
import com.nell.chat.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * OTA App Updater - Downloads and installs APK updates.
 * 
 * Usage:
 * 1. Host a version.json file on your server with: { "versionCode": 2, "versionName": "1.0.1", "apkUrl": "...", "releaseNotes": "..." }
 * 2. Call AppUpdater.checkForUpdate() to get update info
 * 3. Call AppUpdater.downloadAndInstall() to update
 */
object AppUpdater {
    private const val TAG = "AppUpdater"
    
    // Version check URL - update this to your server
    private const val VERSION_URL = "http://91.200.13.114:3000/api/app/version"
    private const val DOWNLOAD_URL = "http://91.200.13.114:3000/api/app/download"
    private const val APK_FILE_NAME = "NellChat_update.apk"
    
    data class UpdateInfo(
        val versionCode: Int,
        val versionName: String,
        val apkUrl: String,
        val releaseNotes: String,
        val isUpdateAvailable: Boolean,
        val isForceUpdate: Boolean
    )
    
    /**
     * Check if a new version is available.
     */
    suspend fun checkForUpdate(): UpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val url = URL(VERSION_URL)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val response = connection.inputStream.bufferedReader().readText()
                val json = JSONObject(response)
                
                val serverVersionCode = json.optInt("versionCode", 1)
                val serverVersionName = json.optString("versionName", "1.0.0")
                val minVersionCode = json.optInt("minVersionCode", 1)
                val releaseNotes = json.optString("releaseNotes", "Bug fixes and improvements")
                val apkUrl = json.optString("downloadUrl", DOWNLOAD_URL)
                
                val currentVersionCode = BuildConfig.VERSION_CODE
                val isUpdateAvailable = serverVersionCode > currentVersionCode
                val isForceUpdate = currentVersionCode < minVersionCode
                
                Log.d(TAG, "Current: $currentVersionCode, Server: $serverVersionCode, Update available: $isUpdateAvailable")
                
                return@withContext UpdateInfo(
                    versionCode = serverVersionCode,
                    versionName = serverVersionName,
                    apkUrl = apkUrl,
                    releaseNotes = releaseNotes,
                    isUpdateAvailable = isUpdateAvailable,
                    isForceUpdate = isForceUpdate
                )
            } else {
                Log.e(TAG, "Version check failed: ${connection.responseCode}")
                return@withContext null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking for update", e)
            return@withContext null
        }
    }
    
    /**
     * Download APK and trigger installation.
     */
    fun downloadAndInstall(
        context: Context,
        updateInfo: UpdateInfo,
        onProgress: (Int) -> Unit = {},
        onDownloadComplete: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        try {
            // Delete old APK if exists
            val apkFile = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                APK_FILE_NAME
            )
            if (apkFile.exists()) {
                apkFile.delete()
            }
            
            // Create download request
            val downloadUrl = if (updateInfo.apkUrl.startsWith("http")) {
                updateInfo.apkUrl
            } else {
                DOWNLOAD_URL
            }
            
            val request = DownloadManager.Request(Uri.parse(downloadUrl)).apply {
                setTitle("NellChat Update")
                setDescription("Downloading version ${updateInfo.versionName}...")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, APK_FILE_NAME)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
            }
            
            val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val downloadId = downloadManager.enqueue(request)
            
            Log.d(TAG, "Download started: $downloadId")
            
            // Register receiver for download completion
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    val id = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1)
                    if (id == downloadId) {
                        Log.d(TAG, "Download complete")
                        try {
                            context.unregisterReceiver(this)
                        } catch (e: Exception) {
                            // Already unregistered
                        }
                        
                        onDownloadComplete()
                        
                        // Install APK
                        installApk(context, apkFile, onError)
                    }
                }
            }
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(
                    receiver,
                    IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                    Context.RECEIVER_EXPORTED
                )
            } else {
                context.registerReceiver(
                    receiver,
                    IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
                )
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Download failed", e)
            onError(e.message ?: "Download failed")
        }
    }
    
    /**
     * Install APK using FileProvider.
     */
    private fun installApk(context: Context, apkFile: File, onError: (String) -> Unit) {
        try {
            if (!apkFile.exists()) {
                onError("APK file not found")
                return
            }
            
            val intent = Intent(Intent.ACTION_VIEW).apply {
                val apkUri: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        apkFile
                    )
                } else {
                    Uri.fromFile(apkFile)
                }
                
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            
            context.startActivity(intent)
            Log.d(TAG, "Install intent launched")
            
        } catch (e: Exception) {
            Log.e(TAG, "Install failed", e)
            onError(e.message ?: "Installation failed")
        }
    }
    
    /**
     * Check if app can install packages.
     */
    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }
    
    /**
     * Open settings to enable install from unknown sources.
     */
    fun openInstallSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}
