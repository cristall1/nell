package com.nell.chat.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.nell.chat.core.ui.theme.TelegramColors
import com.nell.chat.feature.auth.domain.model.User

@Composable
fun MainDrawer(
    currentUser: User?,
    isDarkMode: Boolean,
    onDarkModeToggle: (Boolean) -> Unit,
    onNewGroupClick: () -> Unit,
    onContactsClick: () -> Unit,
    onCallsClick: () -> Unit,
    onSavedMessagesClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onInviteFriendsClick: () -> Unit,
    onHelpClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (isDark) TelegramColors.Dark.Background else TelegramColors.Light.Background)
    ) {
        // Header
        DrawerHeader(
            user = currentUser,
            isDarkMode = isDarkMode,
            onDarkModeToggle = onDarkModeToggle,
            isDark = isDark
        )
        
        // Menu items
        Column(modifier = Modifier.weight(1f)) {
            DrawerMenuItem(
                icon = Icons.Outlined.GroupAdd,
                title = "Создать группу",
                onClick = onNewGroupClick,
                isDark = isDark
            )
            
            DrawerMenuItem(
                icon = Icons.Outlined.Person,
                title = "Контакты",
                onClick = onContactsClick,
                isDark = isDark
            )
            
            DrawerMenuItem(
                icon = Icons.Outlined.Call,
                title = "Звонки",
                onClick = onCallsClick,
                isDark = isDark
            )
            
            DrawerMenuItem(
                icon = Icons.Outlined.Bookmark,
                title = "Избранное",
                onClick = onSavedMessagesClick,
                isDark = isDark
            )
            
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = if (isDark) TelegramColors.Dark.Divider else TelegramColors.Light.Divider
            )
            
            DrawerMenuItem(
                icon = Icons.Outlined.Settings,
                title = "Настройки",
                onClick = onSettingsClick,
                isDark = isDark
            )
            
            DrawerMenuItem(
                icon = Icons.Outlined.PersonAdd,
                title = "Пригласить друзей",
                onClick = onInviteFriendsClick,
                isDark = isDark
            )
            
            DrawerMenuItem(
                icon = Icons.AutoMirrored.Outlined.HelpOutline,
                title = "Помощь",
                onClick = onHelpClick,
                isDark = isDark
            )
        }
        
        // Footer
        Text(
            text = "NellChat для Android v1.0",
            style = MaterialTheme.typography.bodySmall,
            color = if (isDark) TelegramColors.Dark.TextSecondary else TelegramColors.Light.TextSecondary,
            modifier = Modifier
                .padding(16.dp)
                .align(Alignment.CenterHorizontally)
        )
    }
}

@Composable
private fun DrawerHeader(
    user: User?,
    isDarkMode: Boolean,
    onDarkModeToggle: (Boolean) -> Unit,
    isDark: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .background(MaterialTheme.colorScheme.primary)
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.align(Alignment.BottomStart)
        ) {
            // Avatar
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                if (user?.avatarUrl?.isNotEmpty() == true) {
                    AsyncImage(
                        model = user.avatarUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        text = user?.displayName?.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Name
            Text(
                text = user?.displayName ?: "Пользователь",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
            
            // Username / Phone
            user?.username?.let { username ->
                Text(
                    text = "@$username",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
        }
        
        // Dark mode toggle
        IconButton(
            onClick = { onDarkModeToggle(!isDarkMode) },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(40.dp)
        ) {
            Icon(
                imageVector = if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                contentDescription = "Переключить тему",
                tint = Color.White
            )
        }
    }
}

@Composable
private fun DrawerMenuItem(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    isDark: Boolean,
    badge: Int? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isDark) TelegramColors.Dark.TextSecondary else TelegramColors.Light.TextSecondary,
            modifier = Modifier.size(24.dp)
        )
        
        Spacer(modifier = Modifier.width(24.dp))
        
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = if (isDark) TelegramColors.Dark.TextPrimary else TelegramColors.Light.TextPrimary,
            modifier = Modifier.weight(1f)
        )
        
        badge?.let {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = it.toString(),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
