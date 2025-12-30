package com.nell.chat.core.navigation

sealed class Screen(val route: String) {
    // Auth
    data object Login : Screen("login")
    
    // Main
    data object ChatList : Screen("chat_list")
    data object Conversation : Screen("conversation/{chatId}") {
        fun createRoute(chatId: String) = "conversation/$chatId"
    }
    
    // Profile
    data object Profile : Screen("profile?userId={userId}") {
        fun createRoute(userId: String? = null): String {
            return if (userId != null) "profile?userId=$userId" else "profile"
        }
    }
    data object EditProfile : Screen("edit_profile")
    data object UserSearch : Screen("user_search")
    data object Settings : Screen("settings")
    
    // Calls
    data object IncomingCall : Screen("incoming_call/{callId}") {
        fun createRoute(callId: String) = "incoming_call/$callId"
    }
    data object ActiveCall : Screen("active_call/{callId}?isIncoming={isIncoming}") {
        fun createRoute(callId: String, isIncoming: Boolean = false) = 
            "active_call/$callId?isIncoming=$isIncoming"
    }
}
