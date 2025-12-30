package com.nell.chat.core.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Telegram-exact color palette
 */
object TelegramColors {
    
    // === LIGHT THEME ===
    object Light {
        val Primary = Color(0xFF0088CC)
        val PrimaryVariant = Color(0xFF006699)
        val Background = Color(0xFFFFFFFF)
        val Surface = Color(0xFFFFFFFF)
        val SurfaceVariant = Color(0xFFF5F5F5)
        
        // Chat
        val ChatBackground = Color(0xFFE5DDD5)
        val BubbleOwn = Color(0xFFEEFFDE)
        val BubbleOther = Color(0xFFFFFFFF)
        
        // Text
        val TextPrimary = Color(0xFF000000)
        val TextSecondary = Color(0xFF8E959B)
        val TextOnPrimary = Color(0xFFFFFFFF)
        
        // Status & Icons
        val Online = Color(0xFF4CAF50)
        val CheckSent = Color(0xFF8E959B)
        val CheckRead = Color(0xFF4FC3F7)
        val Divider = Color(0xFFD1D1D1)
        val UnreadBadge = Color(0xFF4CAF50)
        
        // Drawer
        val DrawerHeader = Color(0xFF0088CC)
        
        // Input
        val InputBackground = Color(0xFFF0F0F0)
    }
    
    // === DARK THEME (Night Mode) ===
    object Dark {
        val Primary = Color(0xFF5288C1)
        val PrimaryVariant = Color(0xFF4A7DB5)
        val Background = Color(0xFF17212B)
        val Surface = Color(0xFF232E3C)
        val SurfaceVariant = Color(0xFF1E2C3A)
        
        // Chat
        val ChatBackground = Color(0xFF0E1621)
        val BubbleOwn = Color(0xFF2B5278)
        val BubbleOther = Color(0xFF182533)
        
        // Text
        val TextPrimary = Color(0xFFFFFFFF)
        val TextSecondary = Color(0xFF6C7883)
        val TextOnPrimary = Color(0xFFFFFFFF)
        
        // Status & Icons
        val Online = Color(0xFF4CAF50)
        val CheckSent = Color(0xFF6C7883)
        val CheckRead = Color(0xFF7ACBF5)
        val Divider = Color(0xFF303D4D)
        val UnreadBadge = Color(0xFF4CAF50)
        
        // Drawer
        val DrawerHeader = Color(0xFF232E3C)
        
        // Input
        val InputBackground = Color(0xFF242F3D)
    }
}

// Keep old NellChatColors for compatibility
object NellChatColors {
    val TelegramBlue = TelegramColors.Light.Primary
    val TelegramBlueDark = TelegramColors.Light.PrimaryVariant
    val TelegramBlueLight = Color(0xFF64B5F6)
    
    val BackgroundLight = TelegramColors.Light.Background
    val SurfaceLight = TelegramColors.Light.SurfaceVariant
    val SurfaceVariantLight = TelegramColors.Light.SurfaceVariant
    val TextPrimaryLight = TelegramColors.Light.TextPrimary
    val TextSecondaryLight = TelegramColors.Light.TextSecondary
    
    val BackgroundDark = TelegramColors.Dark.Background
    val SurfaceDark = TelegramColors.Dark.Surface
    val SurfaceVariantDark = TelegramColors.Dark.SurfaceVariant
    val TextPrimaryDark = TelegramColors.Dark.TextPrimary
    val TextSecondaryDark = TelegramColors.Dark.TextSecondary
    
    val BubbleOutgoing = TelegramColors.Light.BubbleOwn
    val BubbleOutgoingDark = TelegramColors.Dark.BubbleOwn
    val BubbleIncoming = TelegramColors.Light.BubbleOther
    val BubbleIncomingDark = TelegramColors.Dark.BubbleOther
    
    val OnlineGreen = TelegramColors.Light.Online
    val CheckRead = TelegramColors.Light.CheckRead
    val CheckUnread = TelegramColors.Light.CheckSent
    
    val CallAccept = Color(0xFF4CAF50)
    val CallDecline = Color(0xFFF44336)
    val UnreadBadge = TelegramColors.Light.UnreadBadge
    val InputBackground = TelegramColors.Light.InputBackground
    val InputBackgroundDark = TelegramColors.Dark.InputBackground
}
