package com.nell.chat.core.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nell.chat.feature.auth.presentation.AuthViewModel
import com.nell.chat.feature.auth.presentation.LoginScreen
import com.nell.chat.feature.call.presentation.CallScreen
import com.nell.chat.feature.call.presentation.IncomingCallScreen
import com.nell.chat.feature.chat.presentation.chatlist.ChatListScreen
import com.nell.chat.feature.chat.presentation.conversation.ConversationScreen
import com.nell.chat.feature.profile.presentation.EditProfileScreen
import com.nell.chat.feature.profile.presentation.ProfileScreen
import com.nell.chat.feature.profile.presentation.UserSearchScreen
import com.nell.chat.core.signaling.SignalingManager

private const val ANIMATION_DURATION = 300

@Composable
fun NellChatNavHost(
    navController: NavHostController = rememberNavController(),
    isLoggedIn: Boolean = false,
    signalingManager: SignalingManager? = null
) {
    val startDestination = if (isLoggedIn) Screen.ChatList.route else Screen.Login.route
    
    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = {
            slideIntoContainer(
                AnimatedContentTransitionScope.SlideDirection.Left,
                animationSpec = tween(ANIMATION_DURATION)
            ) + fadeIn(animationSpec = tween(ANIMATION_DURATION))
        },
        exitTransition = {
            slideOutOfContainer(
                AnimatedContentTransitionScope.SlideDirection.Left,
                animationSpec = tween(ANIMATION_DURATION)
            ) + fadeOut(animationSpec = tween(ANIMATION_DURATION))
        },
        popEnterTransition = {
            slideIntoContainer(
                AnimatedContentTransitionScope.SlideDirection.Right,
                animationSpec = tween(ANIMATION_DURATION)
            ) + fadeIn(animationSpec = tween(ANIMATION_DURATION))
        },
        popExitTransition = {
            slideOutOfContainer(
                AnimatedContentTransitionScope.SlideDirection.Right,
                animationSpec = tween(ANIMATION_DURATION)
            ) + fadeOut(animationSpec = tween(ANIMATION_DURATION))
        }
    ) {
        // Auth screens
        composable(Screen.Login.route) {
            LoginScreen(
                onLoginSuccess = {
                    navController.navigate(Screen.ChatList.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            )
        }
        
        // Chat screens
        composable(Screen.ChatList.route) {
            ChatListScreen(
                onChatClick = { chatId ->
                    navController.navigate(Screen.Conversation.createRoute(chatId))
                },
                onProfileClick = {
                    navController.navigate(Screen.Profile.createRoute())
                },
                onSearchClick = {
                    navController.navigate(Screen.UserSearch.route)
                },
                onSettingsClick = {
                    navController.navigate(Screen.Profile.createRoute())
                }
            )
        }
        
        composable(
            route = Screen.Conversation.route,
            arguments = listOf(navArgument("chatId") { type = NavType.StringType })
        ) { backStackEntry ->
            val chatId = backStackEntry.arguments?.getString("chatId") ?: return@composable
            ConversationScreen(
                chatId = chatId,
                onBackClick = { navController.popBackStack() },
                onCallClick = { callId ->
                    navController.navigate(Screen.ActiveCall.createRoute(callId))
                },
                onUserClick = { userId ->
                    navController.navigate(Screen.Profile.createRoute(userId))
                }
            )
        }
        
        // Profile screens - with optional userId
        composable(
            route = Screen.Profile.route,
            arguments = listOf(
                navArgument("userId") { 
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val userId = backStackEntry.arguments?.getString("userId")
            ProfileScreen(
                userId = userId,
                onBackClick = { navController.popBackStack() },
                onEditClick = { navController.navigate(Screen.EditProfile.route) },
                onLogout = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onSendMessage = { chatId ->
                    navController.navigate(Screen.Conversation.createRoute(chatId))
                }
            )
        }
        
        composable(Screen.EditProfile.route) {
            EditProfileScreen(
                onBackClick = { navController.popBackStack() }
            )
        }
        
        composable(Screen.UserSearch.route) {
            UserSearchScreen(
                onBackClick = { navController.popBackStack() },
                onUserClick = { chatId ->
                    navController.navigate(Screen.Conversation.createRoute(chatId))
                }
            )
        }
        
        // Call screens
        composable(
            route = Screen.IncomingCall.route,
            arguments = listOf(navArgument("callId") { type = NavType.StringType })
        ) { backStackEntry ->
            val callId = backStackEntry.arguments?.getString("callId") ?: return@composable
            IncomingCallScreen(
                callId = callId,
                onAccept = {
                    navController.navigate(Screen.ActiveCall.createRoute(callId)) {
                        popUpTo(Screen.IncomingCall.route) { inclusive = true }
                    }
                },
                onDecline = { navController.popBackStack() }
            )
        }
        
        composable(
            route = Screen.ActiveCall.route,
            arguments = listOf(
                navArgument("callId") { type = NavType.StringType },
                navArgument("isIncoming") { 
                    type = NavType.BoolType
                    defaultValue = false
                }
            )
        ) { backStackEntry ->
            val callId = backStackEntry.arguments?.getString("callId") ?: return@composable
            val isIncoming = backStackEntry.arguments?.getBoolean("isIncoming") ?: false
            signalingManager?.let { manager ->
                CallScreen(
                    callId = callId,
                    isIncoming = isIncoming,
                    signalingManager = manager,
                    onEndCall = { navController.popBackStack() }
                )
            }
        }
    }
}
