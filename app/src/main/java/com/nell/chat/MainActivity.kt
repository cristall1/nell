package com.nell.chat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.compose.rememberNavController
import com.nell.chat.core.navigation.NellChatNavHost
import com.nell.chat.core.navigation.Screen
import com.nell.chat.core.signaling.IncomingCall
import com.nell.chat.core.signaling.SignalingManager
import com.nell.chat.core.ui.theme.NellChatTheme
import com.nell.chat.core.ui.theme.TelegramColors
import com.nell.chat.feature.call.presentation.IncomingCallDialog
import com.nell.chat.feature.update.AppUpdater
import com.nell.chat.feature.update.UpdateDialog
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    
    private val viewModel: MainViewModel by viewModels()
    
    @Inject
    lateinit var signalingManager: SignalingManager
    
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        
        splashScreen.setKeepOnScreenCondition {
            viewModel.isLoading.value
        }
        
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        setContent {
            val isLoading by viewModel.isLoading.collectAsState()
            val isLoggedIn by viewModel.isLoggedIn.collectAsState()
            val currentUserId by viewModel.userId.collectAsState()
            val authToken by viewModel.token.collectAsState()
            
            // State variables
            var updateInfo by remember { mutableStateOf<AppUpdater.UpdateInfo?>(null) }
            var showUpdateDialog by remember { mutableStateOf(false) }
            var incomingCall by remember { mutableStateOf<IncomingCall?>(null) }
            var showIncomingCall by remember { mutableStateOf(false) }
            
            val scope = rememberCoroutineScope()
            val navController = rememberNavController()
            
            // Check for updates on launch
            LaunchedEffect(Unit) {
                scope.launch {
                    val info = AppUpdater.checkForUpdate()
                    if (info != null && info.isUpdateAvailable) {
                        updateInfo = info
                        showUpdateDialog = true
                    }
                }
            }
            
            // Connect to signaling when logged in AND listen for incoming calls
            LaunchedEffect(isLoggedIn, currentUserId, authToken) {
                if (isLoggedIn && !currentUserId.isNullOrEmpty()) {
                    // First connect
                    signalingManager.connect(currentUserId!!, authToken)
                    
                    // Then immediately start listening for incoming calls
                    // This ensures we don't miss any calls that arrive right after connecting
                    signalingManager.incomingCallFlow.collect { call ->
                        android.util.Log.d("MainActivity", "📞 INCOMING CALL RECEIVED: ${call.callerName}")
                        incomingCall = call
                        showIncomingCall = true
                    }
                }
            }
            
            // Listen for push update notifications from admin panel
            LaunchedEffect(Unit) {
                viewModel.observeUpdateNotifications().collect { notification ->
                    updateInfo = AppUpdater.UpdateInfo(
                        versionCode = notification.versionCode,
                        versionName = notification.versionName,
                        apkUrl = "/api/app/download",
                        releaseNotes = notification.releaseNotes,
                        isUpdateAvailable = true,
                        isForceUpdate = notification.isForceUpdate
                    )
                    showUpdateDialog = true
                }
            }
            
            NellChatTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // Loading
                    AnimatedVisibility(
                        visible = isLoading,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(TelegramColors.Light.Primary),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                    }
                    
                    // Main content
                    AnimatedVisibility(
                        visible = !isLoading,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        NellChatNavHost(
                            navController = navController,
                            isLoggedIn = isLoggedIn,
                            signalingManager = signalingManager
                        )
                    }
                    
                    // Update dialog
                    if (showUpdateDialog && updateInfo != null) {
                        UpdateDialog(
                            updateInfo = updateInfo!!,
                            onDismiss = { showUpdateDialog = false },
                            onUpdate = { }
                        )
                    }
                    
                    // Incoming call dialog
                    if (showIncomingCall && incomingCall != null) {
                        IncomingCallDialog(
                            call = incomingCall!!,
                            onAccept = {
                                showIncomingCall = false
                                // Use the actual callId from server, not a generated one
                                // Pass isIncoming=true so CallScreen knows to create answer (not offer)
                                navController.navigate(Screen.ActiveCall.createRoute(
                                    callId = incomingCall!!.callId,
                                    isIncoming = true
                                ))
                            },
                            onDecline = {
                                signalingManager.declineCall(incomingCall!!.callId)
                                showIncomingCall = false
                                incomingCall = null
                            }
                        )
                    }
                }
            }
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        signalingManager.disconnect()
    }
}
