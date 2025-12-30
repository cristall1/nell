package com.nell.chat.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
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
import com.nell.chat.core.ui.theme.AppTheme
import com.nell.chat.core.ui.theme.TelegramColors
import com.nell.chat.feature.auth.domain.model.User

data class DrawerItem(
    val title: String,
    val icon: ImageVector,
    val route: String
)

@Composable
fun HomeDrawer(
    user: User?,
    selectedRoute: String,
    onItemClick: (String) -> Unit,
    onHeaderClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    var darkModeEnabled by remember { mutableStateOf(isDark) }
    
    val drawerItems = listOf(
        DrawerItem("Новая группа", Icons.Outlined.Group, "new_group"),
        DrawerItem("Контакты", Icons.Outlined.Person, "contacts"),
        DrawerItem("Звонки", Icons.Outlined.Call, "calls"),
        DrawerItem("Избранное", Icons.Outlined.Bookmark, "saved"),
        DrawerItem("Настройки", Icons.Outlined.Settings, "settings"),
        DrawerItem("Пригласить друзей", Icons.Outlined.PersonAdd, "invite")
    )
    
    ModalDrawerSheet(
        modifier = modifier,
        drawerContainerColor = if (isDark) TelegramColors.Dark.Surface else TelegramColors.Light.Surface
    ) {
        // Header with dark mode toggle
        DrawerHeader(
            user = user,
            isDarkMode = darkModeEnabled,
            onDarkModeToggle = { darkModeEnabled = it },
            onClick = onHeaderClick
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        // Menu items
        drawerItems.forEachIndexed { index, item ->
            if (index == 4) { // Before Settings
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp),
                    color = if (isDark) TelegramColors.Dark.Divider else TelegramColors.Light.Divider
                )
            }
            
            NavigationDrawerItem(
                icon = {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.title,
                        tint = if (isDark) TelegramColors.Dark.TextSecondary else TelegramColors.Light.TextSecondary
                    )
                },
                label = {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isDark) TelegramColors.Dark.TextPrimary else TelegramColors.Light.TextPrimary
                    )
                },
                selected = selectedRoute == item.route,
                onClick = { onItemClick(item.route) },
                colors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    unselectedContainerColor = Color.Transparent
                ),
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
        
        Spacer(modifier = Modifier.weight(1f))
        
        // Footer with version
        HorizontalDivider(
            color = if (isDark) TelegramColors.Dark.Divider else TelegramColors.Light.Divider
        )
        Text(
            text = "NellChat для Android v1.0",
            style = MaterialTheme.typography.bodySmall,
            color = if (isDark) TelegramColors.Dark.TextSecondary else TelegramColors.Light.TextSecondary,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun DrawerHeader(
    user: User?,
    isDarkMode: Boolean,
    onDarkModeToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primary)
            .padding(top = 48.dp, bottom = 16.dp, start = 16.dp, end = 16.dp)
    ) {
        // Dark mode toggle
        IconButton(
            onClick = { onDarkModeToggle(!isDarkMode) },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(36.dp)
        ) {
            Icon(
                imageVector = if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                contentDescription = "Переключить тему",
                tint = Color.White.copy(alpha = 0.8f)
            )
        }
        
        Column(
            modifier = Modifier.clickable { onClick() }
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
                        text = (user?.displayName?.firstOrNull() 
                            ?: user?.username?.firstOrNull() 
                            ?: '?').uppercaseChar().toString(),
                        fontSize = 26.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Name
            Text(
                text = user?.displayName?.ifBlank { user.username } ?: "User",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
            
            Spacer(modifier = Modifier.height(4.dp))
            
            // Username
            Text(
                text = "@${user?.username ?: "username"}",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.7f)
            )
        }
    }
}
