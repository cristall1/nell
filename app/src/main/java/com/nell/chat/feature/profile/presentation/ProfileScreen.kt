package com.nell.chat.feature.profile.presentation

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.nell.chat.core.ui.theme.TelegramColors
import com.nell.chat.core.util.TimeUtil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    userId: String? = null,
    onBackClick: () -> Unit,
    onEditClick: () -> Unit,
    onLogout: () -> Unit,
    onSendMessage: (String) -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val isDark = isSystemInDarkTheme()
    val clipboardManager = LocalClipboardManager.current
    
    // Load user data
    LaunchedEffect(userId) {
        viewModel.loadUser(userId)
    }
    
    val isOwnProfile = userId == null || uiState.isOwnProfile
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val listState = rememberLazyListState()
    
    // Calculate if header is collapsed
    val isCollapsed by remember {
        derivedStateOf { scrollBehavior.state.collapsedFraction > 0.5f }
    }
    
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            ProfileTopBar(
                title = uiState.displayName,
                subtitle = if (uiState.isOnline) "в сети" else TimeUtil.formatLastSeen(uiState.lastSeen, false),
                avatarUrl = uiState.avatarUrl,
                avatarInitial = uiState.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                isCollapsed = isCollapsed,
                scrollBehavior = scrollBehavior,
                onBackClick = onBackClick,
                onEditClick = if (isOwnProfile) onEditClick else null,
                isDark = isDark
            )
        },
        floatingActionButton = {
            if (!isOwnProfile) {
                FloatingActionButton(
                    onClick = { onSendMessage(uiState.chatId) },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Message,
                        contentDescription = "Написать",
                        tint = Color.White
                    )
                }
            }
        }
    ) { paddingValues ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(if (isDark) TelegramColors.Dark.Background else TelegramColors.Light.Background)
            ) {
                // Info section
                item {
                    ProfileInfoSection(
                        username = uiState.username,
                        phone = uiState.phone,
                        bio = uiState.bio,
                        isDark = isDark,
                        onCopyUsername = {
                            clipboardManager.setText(AnnotatedString("@${uiState.username}"))
                        }
                    )
                }
                
                // Notifications (only for other users)
                if (!isOwnProfile) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        NotificationsSetting(isDark = isDark)
                    }
                }
                
                // Shared media
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    SharedMediaSection(isDark = isDark)
                }
                
                // Actions for other users
                if (!isOwnProfile) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        OtherUserActions(
                            onBlockClick = { /* TODO */ },
                            isDark = isDark
                        )
                    }
                }
                
                // Logout for own profile
                if (isOwnProfile) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        LogoutSection(onLogout = onLogout, isDark = isDark)
                    }
                }
                
                item { Spacer(modifier = Modifier.height(100.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileTopBar(
    title: String,
    subtitle: String,
    avatarUrl: String,
    avatarInitial: String,
    isCollapsed: Boolean,
    scrollBehavior: TopAppBarScrollBehavior,
    onBackClick: () -> Unit,
    onEditClick: (() -> Unit)?,
    isDark: Boolean
) {
    val avatarSize by animateDpAsState(
        targetValue = if (isCollapsed) 40.dp else 100.dp,
        label = "avatarSize"
    )
    
    LargeTopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isCollapsed) {
                    // Small avatar in collapsed state
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarUrl.isNotEmpty()) {
                            AsyncImage(
                                model = avatarUrl,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                text = avatarInitial,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                }
                
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    if (isCollapsed) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад",
                    tint = Color.White
                )
            }
        },
        actions = {
            onEditClick?.let { onClick ->
                IconButton(onClick = onClick) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Редактировать",
                        tint = Color.White
                    )
                }
            }
        },
        colors = TopAppBarDefaults.largeTopAppBarColors(
            containerColor = MaterialTheme.colorScheme.primary,
            scrolledContainerColor = MaterialTheme.colorScheme.primary
        ),
        scrollBehavior = scrollBehavior
    )
}

@Composable
private fun ProfileInfoSection(
    username: String,
    phone: String,
    bio: String,
    isDark: Boolean,
    onCopyUsername: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isDark) TelegramColors.Dark.Surface else Color.White)
            .padding(16.dp)
    ) {
        // Username
        if (username.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCopyUsername() }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "@$username",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Имя пользователя",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isDark) TelegramColors.Dark.TextSecondary else TelegramColors.Light.TextSecondary
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = "Копировать",
                    tint = if (isDark) TelegramColors.Dark.TextSecondary else TelegramColors.Light.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            
            HorizontalDivider(
                color = if (isDark) TelegramColors.Dark.Divider else TelegramColors.Light.Divider,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
        
        // Phone
        if (phone.isNotBlank()) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Text(
                    text = phone,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Мобильный",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isDark) TelegramColors.Dark.TextSecondary else TelegramColors.Light.TextSecondary
                )
            }
            
            HorizontalDivider(
                color = if (isDark) TelegramColors.Dark.Divider else TelegramColors.Light.Divider,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
        
        // Bio
        if (bio.isNotBlank()) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Text(
                    text = bio,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isDark) TelegramColors.Dark.TextPrimary else TelegramColors.Light.TextPrimary
                )
                Text(
                    text = "О себе",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isDark) TelegramColors.Dark.TextSecondary else TelegramColors.Light.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun NotificationsSetting(isDark: Boolean) {
    var notificationsEnabled by remember { mutableStateOf(true) }
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isDark) TelegramColors.Dark.Surface else Color.White)
            .clickable { notificationsEnabled = !notificationsEnabled }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Notifications,
                contentDescription = null,
                tint = if (isDark) TelegramColors.Dark.TextSecondary else TelegramColors.Light.TextSecondary
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = "Уведомления",
                style = MaterialTheme.typography.bodyLarge,
                color = if (isDark) TelegramColors.Dark.TextPrimary else TelegramColors.Light.TextPrimary
            )
        }
        Switch(
            checked = notificationsEnabled,
            onCheckedChange = { notificationsEnabled = it },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
private fun SharedMediaSection(isDark: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isDark) TelegramColors.Dark.Surface else Color.White)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { /* Open media gallery */ }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Photo,
                contentDescription = null,
                tint = if (isDark) TelegramColors.Dark.TextSecondary else TelegramColors.Light.TextSecondary
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Медиа, ссылки и документы",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isDark) TelegramColors.Dark.TextPrimary else TelegramColors.Light.TextPrimary
                )
                Text(
                    text = "0 фото, 0 видео, 0 файлов",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isDark) TelegramColors.Dark.TextSecondary else TelegramColors.Light.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun OtherUserActions(
    onBlockClick: () -> Unit,
    isDark: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isDark) TelegramColors.Dark.Surface else Color.White)
    ) {
        // Block user
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onBlockClick() }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Block,
                contentDescription = null,
                tint = Color(0xFFE53935) // Red
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = "Заблокировать пользователя",
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFFE53935)
            )
        }
    }
}

@Composable
private fun LogoutSection(
    onLogout: () -> Unit,
    isDark: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isDark) TelegramColors.Dark.Surface else Color.White)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onLogout() }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Выйти",
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFFE53935)
            )
        }
    }
}
