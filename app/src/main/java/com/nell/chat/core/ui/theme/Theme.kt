package com.nell.chat.core.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val TelegramLightColorScheme = lightColorScheme(
    primary = TelegramColors.Light.Primary,
    onPrimary = TelegramColors.Light.TextOnPrimary,
    primaryContainer = TelegramColors.Light.Primary,
    onPrimaryContainer = TelegramColors.Light.TextOnPrimary,
    secondary = TelegramColors.Light.Primary,
    onSecondary = TelegramColors.Light.TextOnPrimary,
    background = TelegramColors.Light.Background,
    onBackground = TelegramColors.Light.TextPrimary,
    surface = TelegramColors.Light.Surface,
    onSurface = TelegramColors.Light.TextPrimary,
    surfaceVariant = TelegramColors.Light.SurfaceVariant,
    onSurfaceVariant = TelegramColors.Light.TextSecondary,
    outline = TelegramColors.Light.Divider,
    outlineVariant = TelegramColors.Light.Divider
)

private val TelegramDarkColorScheme = darkColorScheme(
    primary = TelegramColors.Dark.Primary,
    onPrimary = TelegramColors.Dark.TextOnPrimary,
    primaryContainer = TelegramColors.Dark.Primary,
    onPrimaryContainer = TelegramColors.Dark.TextOnPrimary,
    secondary = TelegramColors.Dark.Primary,
    onSecondary = TelegramColors.Dark.TextOnPrimary,
    background = TelegramColors.Dark.Background,
    onBackground = TelegramColors.Dark.TextPrimary,
    surface = TelegramColors.Dark.Surface,
    onSurface = TelegramColors.Dark.TextPrimary,
    surfaceVariant = TelegramColors.Dark.SurfaceVariant,
    onSurfaceVariant = TelegramColors.Dark.TextSecondary,
    outline = TelegramColors.Dark.Divider,
    outlineVariant = TelegramColors.Dark.Divider
)

@Composable
fun NellChatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) TelegramDarkColorScheme else TelegramLightColorScheme
    
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = if (darkTheme) {
                TelegramColors.Dark.Surface.toArgb()
            } else {
                TelegramColors.Light.Primary.toArgb()
            }
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NellChatTypography,
        content = content
    )
}

/**
 * Helper object to get current theme colors in Composable context
 */
object AppTheme {
    @Composable
    fun bubbleOwn(): Color = if (isSystemInDarkTheme()) 
        TelegramColors.Dark.BubbleOwn else TelegramColors.Light.BubbleOwn
    
    @Composable
    fun bubbleOther(): Color = if (isSystemInDarkTheme()) 
        TelegramColors.Dark.BubbleOther else TelegramColors.Light.BubbleOther
    
    @Composable
    fun chatBackground(): Color = if (isSystemInDarkTheme()) 
        TelegramColors.Dark.ChatBackground else TelegramColors.Light.ChatBackground
    
    @Composable
    fun textPrimary(): Color = if (isSystemInDarkTheme()) 
        TelegramColors.Dark.TextPrimary else TelegramColors.Light.TextPrimary
    
    @Composable
    fun textSecondary(): Color = if (isSystemInDarkTheme()) 
        TelegramColors.Dark.TextSecondary else TelegramColors.Light.TextSecondary
    
    @Composable
    fun checkRead(): Color = if (isSystemInDarkTheme()) 
        TelegramColors.Dark.CheckRead else TelegramColors.Light.CheckRead
    
    @Composable
    fun checkSent(): Color = if (isSystemInDarkTheme()) 
        TelegramColors.Dark.CheckSent else TelegramColors.Light.CheckSent
    
    @Composable
    fun inputBackground(): Color = if (isSystemInDarkTheme()) 
        TelegramColors.Dark.InputBackground else TelegramColors.Light.InputBackground
    
    @Composable
    fun drawerHeader(): Color = if (isSystemInDarkTheme()) 
        TelegramColors.Dark.DrawerHeader else TelegramColors.Light.DrawerHeader
    
    @Composable
    fun bubbleTextOwn(): Color = if (isSystemInDarkTheme()) 
        Color.White else TelegramColors.Light.TextPrimary
    
    @Composable
    fun bubbleTextOther(): Color = if (isSystemInDarkTheme()) 
        Color.White else TelegramColors.Light.TextPrimary
    
    @Composable
    fun bubbleTimeOwn(): Color = if (isSystemInDarkTheme()) 
        Color.White.copy(alpha = 0.6f) else Color(0xFF5DA05E)
    
    @Composable
    fun bubbleTimeOther(): Color = if (isSystemInDarkTheme()) 
        Color.White.copy(alpha = 0.6f) else TelegramColors.Light.TextSecondary
}
