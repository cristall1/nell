package com.nell.chat.feature.chat.presentation.conversation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.nell.chat.core.ui.theme.AppTheme
import com.nell.chat.core.ui.theme.TelegramColors
import com.nell.chat.core.util.TimeUtil
import com.nell.chat.feature.chat.domain.model.Message
import com.nell.chat.feature.chat.domain.model.MessageStatus
import com.nell.chat.feature.chat.domain.model.MessageType
import com.nell.chat.feature.chat.presentation.components.FullscreenMediaViewer
import com.nell.chat.feature.chat.presentation.components.VideoCircleRecordingOverlay
import com.nell.chat.feature.chat.presentation.components.VoiceRecordingButton
import com.nell.chat.feature.chat.presentation.components.RecordMode
import com.nell.chat.feature.chat.presentation.components.VideoCircleBubble
import com.nell.chat.feature.chat.presentation.components.VoiceMessageBubble

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ConversationScreen(
    chatId: String,
    onBackClick: () -> Unit,
    onCallClick: (String) -> Unit,
    onUserClick: (String) -> Unit = {},
    viewModel: ConversationViewModel = hiltViewModel()
) {
    val messages by viewModel.messages.collectAsState()
    val chat by viewModel.chat.collectAsState()
    val isSending by viewModel.isSending.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val isDark = isSystemInDarkTheme()

    var messageText by rememberSaveable { mutableStateOf("") }
    var mediaViewerState by remember { mutableStateOf<Pair<Int, List<Message>>?>(null) }
    var showVideoCircleRecording by remember { mutableStateOf(false) }
    var recordMode by remember { mutableStateOf(RecordMode.VOICE) }

    // Handle events
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ConversationEvent.MessageSent -> {
                    messageText = "" // Clear only on success
                    listState.animateScrollToItem(0)
                }
                is ConversationEvent.Error -> {
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    // Also scroll when messages change and we're near the bottom
    LaunchedEffect(messages.size) {
        if (listState.firstVisibleItemIndex <= 2) {
            listState.animateScrollToItem(0)
        }
    }
    
    // Video Circle Recording Overlay
    VideoCircleRecordingOverlay(
        isVisible = showVideoCircleRecording,
        onDismiss = { showVideoCircleRecording = false },
        onVideoRecorded = { file, duration ->
            viewModel.sendVideoCircleMessage(file, duration)
        }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable {
                            chat?.otherUser?.userId?.let { onUserClick(it) }
                        }
                    ) {
                        // Avatar
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (chat?.otherUser?.avatarUrl?.isNotEmpty() == true) {
                                AsyncImage(
                                    model = chat?.otherUser?.avatarUrl,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(
                                    text = chat?.otherUser?.displayName?.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = chat?.otherUser?.displayName?.ifBlank { chat?.otherUser?.username } ?: "Чат",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            chat?.otherUser?.let { user ->
                                Text(
                                    text = TimeUtil.formatLastSeen(user.lastSeen, user.isOnline),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (user.isOnline) Color(0xFF8FD468) else Color.White.copy(alpha = 0.7f),
                                    fontSize = 13.sp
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
                    IconButton(onClick = { 
                        chat?.otherUser?.let { user ->
                            val callId = "audio_${user.userId}_${user.displayName ?: user.username}"
                            onCallClick(callId)
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Outlined.Call,
                            contentDescription = "Звонок",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = { 
                        chat?.otherUser?.let { user ->
                            val callId = "video_${user.userId}_${user.displayName ?: user.username}"
                            onCallClick(callId)
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Outlined.Videocam,
                            contentDescription = "Видеозвонок",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(AppTheme.chatBackground())
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    reverseLayout = true
                ) {
                    items(
                        items = messages.distinctBy { it.messageId }.reversed(),
                        key = { it.messageId }
                    ) { message ->
                        MessageBubble(
                            message = message,
                            onMediaClick = {
                                val mediaMessages = messages.filter { it.mediaType == MessageType.IMAGE || it.mediaType == MessageType.VIDEO }
                                val startIndex = mediaMessages.indexOfFirst { it.messageId == message.messageId }
                                if (startIndex != -1) {
                                    mediaViewerState = startIndex to mediaMessages
                                }
                            },
                            modifier = Modifier.animateItemPlacement(
                                animationSpec = tween(300)
                            )
                        )
                    }
                }
            }

            MessageInputBar(
                text = messageText,
                onTextChange = { messageText = it },
                onSendClick = {
                    val textToSend = messageText.trim()
                    if (textToSend.isNotBlank() && !isSending) {
                        messageText = ""
                        viewModel.sendMessage(textToSend)
                    }
                },
                onVoiceRecorded = { file, duration ->
                    viewModel.sendVoiceMessage(file, duration)
                },
                onMediaPicked = { uri, isVideo ->
                    viewModel.sendMediaMessage(uri, if (isVideo) MessageType.VIDEO else MessageType.IMAGE)
                },
                onVideoCircleClick = {
                    showVideoCircleRecording = true
                },
                isSending = isSending,
                isDark = isDark,
                recordMode = recordMode,
                onRecordModeChange = { recordMode = it }
            )
        }
        
        mediaViewerState?.let { (startIndex, mediaMessages) ->
            FullscreenMediaViewer(
                messages = mediaMessages,
                startIndex = startIndex,
                onClose = { mediaViewerState = null }
            )
        }
    }
}

@Composable
private fun MessageBubble(
    message: Message,
    onMediaClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val maxWidth = screenWidth * 0.78f
    val isDark = isSystemInDarkTheme()

    val ownBubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = 18.dp,
        bottomEnd = 4.dp
    )
    val otherBubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = 4.dp,
        bottomEnd = 18.dp
    )

    val bubbleColor = if (message.isOwn) AppTheme.bubbleOwn() else AppTheme.bubbleOther()
    val textColor = if (message.isOwn) AppTheme.bubbleTextOwn() else AppTheme.bubbleTextOther()
    val timeColor = if (message.isOwn) AppTheme.bubbleTimeOwn() else AppTheme.bubbleTimeOther()
    val bubbleShape = if (message.isOwn) ownBubbleShape else otherBubbleShape

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isOwn) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .clip(bubbleShape)
                .background(bubbleColor)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Column {
                if (message.mediaUrl.isNotEmpty()) {
                    when (message.mediaType) {
                        MessageType.IMAGE -> {
                            AsyncImage(
                                model = message.mediaUrl,
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onMediaClick),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        MessageType.VIDEO -> {
                            VideoMessagePlayer(
                                videoUrl = message.mediaUrl,
                                isOwn = message.isOwn,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onMediaClick)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        else -> {}
                    }
                }

                if (message.text.isNotEmpty()) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor,
                        lineHeight = 20.sp
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = TimeUtil.formatMessageTime(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = timeColor,
                        fontSize = 11.sp
                    )

                    if (message.isOwn) {
                        Spacer(modifier = Modifier.width(3.dp))
                        MessageStatusIcon(message.status, timeColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageStatusIcon(status: MessageStatus, tintColor: Color) {
    val icon = when (status) {
        MessageStatus.SENDING -> Icons.Default.Schedule
        MessageStatus.SENT -> Icons.Default.Done
        MessageStatus.DELIVERED -> Icons.Default.DoneAll
        MessageStatus.READ -> Icons.Default.DoneAll
    }

    val tint = when (status) {
        MessageStatus.READ -> AppTheme.checkRead()
        else -> tintColor
    }

    Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(16.dp),
        tint = tint
    )
}



@Composable
private fun MessageInputBar(
    text: String,
    onTextChange: (String) -> Unit,
    onSendClick: () -> Unit,
    onVoiceRecorded: (java.io.File, Long) -> Unit,
    onMediaPicked: (Uri, Boolean) -> Unit,
    onVideoCircleClick: () -> Unit,
    isSending: Boolean,
    isDark: Boolean,
    recordMode: RecordMode,
    onRecordModeChange: (RecordMode) -> Unit
) {
    var showAttachMenu by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri: Uri? -> uri?.let { onMediaPicked(it, false) } }
    )

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri: Uri? -> uri?.let { onMediaPicked(it, true) } }
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isDark) TelegramColors.Dark.Surface else Color.White)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            IconButton(
                onClick = { showAttachMenu = true },
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AttachFile,
                    contentDescription = "Прикрепить",
                    tint = if (isDark) TelegramColors.Dark.TextSecondary else Color(0xFF8E959B),
                    modifier = Modifier.size(24.dp)
                )
            }

            DropdownMenu(
                expanded = showAttachMenu,
                onDismissRequest = { showAttachMenu = false }
            ) {
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Outlined.Image, contentDescription = null, tint = Color(0xFF2196F3), modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Фото", fontSize = 15.sp)
                        }
                    },
                    onClick = {
                        showAttachMenu = false
                        imagePickerLauncher.launch("image/*")
                    }
                )
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Outlined.Videocam, contentDescription = null, tint = Color(0xFFE91E63), modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Видео", fontSize = 15.sp)
                        }
                    },
                    onClick = {
                        showAttachMenu = false
                        videoPickerLauncher.launch("video/*")
                    }
                )
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF9C27B0)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Videocam,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Видео кружок", fontSize = 15.sp)
                        }
                    },
                    onClick = {
                        showAttachMenu = false
                        onVideoCircleClick()
                    }
                )
            }
        }

        TextField(
            value = text,
            onValueChange = onTextChange,
            placeholder = { Text("Сообщение", color = if (isDark) TelegramColors.Dark.TextSecondary else Color(0xFFA0A0A0), style = MaterialTheme.typography.bodyLarge) },
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 44.dp, max = 120.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = if (isDark) TelegramColors.Dark.InputBackground else Color(0xFFF0F2F5),
                unfocusedContainerColor = if (isDark) TelegramColors.Dark.InputBackground else Color(0xFFF0F2F5),
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = MaterialTheme.colorScheme.primary
            ),
            shape = RoundedCornerShape(22.dp),
            textStyle = MaterialTheme.typography.bodyLarge,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (text.isNotBlank() && !isSending) onSendClick() }),
            singleLine = false,
            maxLines = 5
        )

        Spacer(modifier = Modifier.width(4.dp))

        // Voice/Video recording button
        VoiceRecordingButton(
            hasText = text.isNotBlank(),
            isSending = isSending,
            isDark = isDark,
            recordMode = recordMode,
            onRecordModeChange = onRecordModeChange,
            onSendClick = onSendClick,
            onVoiceRecorded = onVoiceRecorded,
            modifier = Modifier.size(48.dp)
        )
    }
}


@Composable
private fun VideoMessagePlayer(
    videoUrl: String,
    isOwn: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var hasError by remember { mutableStateOf(false) }

    val exoPlayer = remember {
        try {
            androidx.media3.exoplayer.ExoPlayer.Builder(context).build().apply {
                setMediaItem(androidx.media3.common.MediaItem.fromUri(videoUrl))
                repeatMode = androidx.media3.common.Player.REPEAT_MODE_OFF
                prepare()
            }
        } catch (e: Exception) {
            hasError = true
            null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exoPlayer?.release()
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .clickable {
                exoPlayer?.let { player ->
                    if (isPlaying) {
                        player.pause()
                    } else {
                        player.play()
                    }
                    isPlaying = !isPlaying
                }
            }
    ) {
        if (hasError || exoPlayer == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("Ошибка загрузки видео", color = Color.White, style = MaterialTheme.typography.bodySmall)
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    androidx.media3.ui.PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        layoutParams = android.widget.FrameLayout.LayoutParams(
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (!isPlaying) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Воспроизвести",
                        tint = Color.White,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }
        }
    }
}