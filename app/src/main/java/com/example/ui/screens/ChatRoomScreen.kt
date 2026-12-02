package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.i18n.LocalSomChatStrings
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.MessageStatus
import com.example.model.PublicProfile
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.ui.components.CenteredLoadingBox
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.MessageStatusIcon
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatConversationTimestamp
import com.example.ui.components.formatMessageTime
import com.example.ui.theme.LocalSomChatColors
import com.example.ui.viewmodel.ChatViewModel

private val QUICK_EMOJIS = listOf("❤️", "👍", "😂", "🔥", "🤲", "✨", "🎉", "🇸🇴")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    currentUser: UserAccount,
    peerUid: String,
    allConversations: List<Conversation>,
    chatViewModel: ChatViewModel,
    onToggleBlock: (targetUid: String, block: Boolean) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalSomChatStrings.current
    val extendedColors = LocalSomChatColors.current

    val conversation by chatViewModel.conversationState.collectAsStateWithLifecycle()
    val messagesState by chatViewModel.messagesState.collectAsStateWithLifecycle()
    val peerProfile by chatViewModel.peerProfileState.collectAsStateWithLifecycle()
    val actionError by chatViewModel.actionError.collectAsStateWithLifecycle()

    val isBlocked = peerUid in currentUser.blockedUserIds
    var messageInput by remember { mutableStateOf("") }
    var showEmojiBar by remember { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var editingTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var forwardTargetMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var deleteTargetMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    var showPeerProfileDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionError) {
        val err = actionError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(err)
        chatViewModel.clearError()
    }

    val peerName = peerProfile?.displayName
        ?: conversation?.participantNames?.get(peerUid)
        ?: "SomChat User"
    val peerPhoto = if (peerProfile?.showProfilePhoto == false) {
        null
    } else {
        peerProfile?.photoUrl ?: conversation?.participantPhotos?.get(peerUid)
    }
    val isPeerOnline = peerProfile?.showOnlineStatus == true && peerProfile?.online == true
    val isPeerTyping = conversation?.typingUids?.contains(peerUid) == true

    LaunchedEffect(conversation, messagesState) {
        val conv = conversation ?: return@LaunchedEffect
        val msgs = (messagesState as? UiState.Success)?.data ?: return@LaunchedEffect
        chatViewModel.markRead(conv, msgs)
    }

    var hasScrolledInitially by remember { mutableStateOf(false) }
    LaunchedEffect((messagesState as? UiState.Success)?.data?.size ?: 0) {
        val count = (messagesState as? UiState.Success)?.data?.size ?: 0
        if (count > 0) {
            if (!hasScrolledInitially) {
                listState.scrollToItem(count - 1)
                hasScrolledInitially = true
            } else {
                listState.animateScrollToItem(count - 1)
            }
        }
    }

    DisposableEffect(conversation?.id) {
        onDispose {
            conversation?.let { chatViewModel.setTyping(it, false) }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.cancel
                        )
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { showPeerProfileDialog = true }
                            .padding(vertical = 4.dp)
                    ) {
                        UserAvatar(
                            displayName = peerName,
                            photoUrl = peerPhoto,
                            size = 40.dp,
                            showOnlineDot = true,
                            isOnline = isPeerOnline
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = peerName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subtitle = when {
                                isPeerTyping -> strings.typingIndicator
                                isPeerOnline -> strings.onlineLabel
                                peerProfile?.showLastSeen == true && peerProfile?.lastSeen != null ->
                                    formatConversationTimestamp(peerProfile?.lastSeen)
                                else -> strings.lastSeenHidden
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPeerTyping || isPeerOnline) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                },
                actions = {
                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.testTag("chat_menu_button")
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = strings.viewProfile)
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(strings.viewProfile) },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    showPeerProfileDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isBlocked) strings.unblockUser else strings.blockUser) },
                                leadingIcon = { Icon(Icons.Default.Block, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    onToggleBlock(peerUid, !isBlocked)
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
        ) {
            if (conversation == null && messagesState !is UiState.Error) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (isBlocked) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.blockedBanner,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                when (val state = messagesState) {
                    is UiState.Loading -> CenteredLoadingBox()
                    is UiState.Error -> ErrorStateCard(
                        message = state.message,
                        modifier = Modifier.padding(16.dp)
                    )
                    is UiState.Success -> {
                        val messages = state.data
                        if (messages.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = strings.noMessagesYet,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = strings.sayHelloHint,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(messages, key = { it.id }) { msg ->
                                    val isMine = msg.senderId == currentUser.userId
                                    MessageBubble(
                                        message = msg,
                                        isMine = isMine,
                                        onLongClick = {
                                            if (!msg.deleted) selectedMessage = msg
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Reply / Edit preview banner
            AnimatedVisibility(visible = replyTarget != null || editingTarget != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(34.dp)
                                .background(extendedColors.goldAccent, RoundedCornerShape(2.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (editingTarget != null) {
                                    strings.editingMessage
                                } else {
                                    val senderLabel = if (replyTarget?.senderId == currentUser.userId) {
                                        currentUser.displayName
                                    } else {
                                        peerName
                                    }
                                    "${strings.replyingTo} $senderLabel"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = editingTarget?.text ?: replyTarget?.text.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                replyTarget = null
                                editingTarget = null
                                messageInput = ""
                            }
                        ) {
                            Icon(Icons.Default.Close, contentDescription = strings.cancel)
                        }
                    }
                }
            }

            // Quick Emoji Picker Bar
            AnimatedVisibility(visible = showEmojiBar) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(QUICK_EMOJIS + listOf("😊", "🙏", "💚", "🌟", "👏", "🤝")) { emoji ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clickable { messageInput += emoji }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = emoji, fontSize = 20.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Message Composer
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    IconButton(
                        onClick = { showEmojiBar = !showEmojiBar },
                        modifier = Modifier.testTag("emoji_toggle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEmotions,
                            contentDescription = strings.react,
                            tint = if (showEmojiBar) extendedColors.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = messageInput,
                        onValueChange = { newText ->
                            if (newText.length <= 4000) {
                                messageInput = newText
                                conversation?.let { conv ->
                                    if (!isBlocked) chatViewModel.onTypingChanged(conv, newText)
                                }
                            }
                        },
                        placeholder = { Text(strings.typeMessagePlaceholder) },
                        enabled = !isBlocked,
                        maxLines = 4,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("message_input")
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    val canSend = messageInput.isNotBlank() && !isBlocked && conversation != null
                    Surface(
                        onClick = {
                            val conv = conversation ?: return@Surface
                            val trimmed = messageInput.trim()
                            if (trimmed.isEmpty()) return@Surface

                            val editMsg = editingTarget
                            if (editMsg != null) {
                                val msgs = (messagesState as? UiState.Success)?.data.orEmpty()
                                val isLast = msgs.lastOrNull()?.id == editMsg.id
                                chatViewModel.editMessage(editMsg.id, trimmed, isLast)
                                editingTarget = null
                            } else {
                                val reply = replyTarget
                                val replyName = reply?.let {
                                    if (it.senderId == currentUser.userId) currentUser.displayName else peerName
                                }
                                chatViewModel.sendMessage(
                                    conversation = conv,
                                    text = trimmed,
                                    replyToMessage = reply,
                                    replyToSenderName = replyName
                                )
                                replyTarget = null
                            }
                            messageInput = ""
                            showEmojiBar = false
                        },
                        enabled = canSend,
                        shape = CircleShape,
                        color = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("send_message_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (editingTarget != null) Icons.Default.Edit else Icons.AutoMirrored.Filled.Send,
                                contentDescription = strings.send,
                                tint = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    // Message Action Bottom Sheet (Reply, React, Forward, Edit, Delete)
    selectedMessage?.let { msg ->
        val isMine = msg.senderId == currentUser.userId
        ModalBottomSheet(onDismissRequest = { selectedMessage = null }) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(QUICK_EMOJIS) { emoji ->
                        Surface(
                            shape = CircleShape,
                            color = if (msg.reactions[currentUser.userId] == emoji) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier
                                .size(46.dp)
                                .clickable {
                                    chatViewModel.toggleReaction(msg, emoji)
                                    selectedMessage = null
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 22.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider()

                ActionRow(
                    icon = Icons.AutoMirrored.Filled.Reply,
                    label = strings.reply,
                    onClick = {
                        editingTarget = null
                        replyTarget = msg
                        selectedMessage = null
                    }
                )
                ActionRow(
                    icon = Icons.AutoMirrored.Filled.Forward,
                    label = strings.forward,
                    onClick = {
                        forwardTargetMessage = msg
                        selectedMessage = null
                    }
                )
                if (isMine) {
                    ActionRow(
                        icon = Icons.Default.Edit,
                        label = strings.edit,
                        onClick = {
                            replyTarget = null
                            editingTarget = msg
                            messageInput = msg.text
                            selectedMessage = null
                        }
                    )
                    ActionRow(
                        icon = Icons.Default.Delete,
                        label = strings.delete,
                        tint = MaterialTheme.colorScheme.error,
                        onClick = {
                            deleteTargetMessage = msg
                            selectedMessage = null
                        }
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    // Forward Message Dialog
    forwardTargetMessage?.let { msgToForward ->
        AlertDialog(
            onDismissRequest = { forwardTargetMessage = null },
            title = { Text(strings.forwardToTitle) },
            text = {
                val otherConvs = allConversations.filter { it.id != conversation?.id }
                if (otherConvs.isEmpty()) {
                    Text(strings.noChatsTitle)
                } else {
                    LazyColumn(modifier = Modifier.height(220.dp)) {
                        items(otherConvs, key = { it.id }) { targetConv ->
                            val otherUid = targetConv.participantUids.firstOrNull { it != currentUser.userId }.orEmpty()
                            val otherName = targetConv.participantNames[otherUid] ?: "SomChat User"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        chatViewModel.forwardMessageTo(targetConv, msgToForward.text)
                                        forwardTargetMessage = null
                                    }
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    displayName = otherName,
                                    photoUrl = targetConv.participantPhotos?.get(otherUid),
                                    size = 36.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(text = otherName, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { forwardTargetMessage = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Confirm Delete Dialog
    deleteTargetMessage?.let { msgToDelete ->
        AlertDialog(
            onDismissRequest = { deleteTargetMessage = null },
            title = { Text(strings.delete) },
            text = { Text(strings.deleteMessageConfirm) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val msgs = (messagesState as? UiState.Success)?.data.orEmpty()
                        val isLast = msgs.lastOrNull()?.id == msgToDelete.id
                        chatViewModel.softDeleteMessage(msgToDelete.id, isLast, strings.messageDeletedPreview)
                        deleteTargetMessage = null
                    }
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetMessage = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Peer Profile Modal
    if (showPeerProfileDialog) {
        PeerProfileDialog(
            peerName = peerName,
            peerPhoto = peerPhoto,
            peerProfile = peerProfile,
            isOnline = isPeerOnline,
            onDismiss = { showPeerProfileDialog = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    onLongClick: () -> Unit
) {
    val strings = LocalSomChatStrings.current
    val extendedColors = LocalSomChatColors.current

    val bubbleColor = if (isMine) extendedColors.sentBubble else extendedColors.receivedBubble
    val textColor = if (isMine) extendedColors.onSentBubble else extendedColors.onReceivedBubble
    val metaColor = if (isMine) {
        Color.White.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val bubbleShape = if (isMine) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp)
    } else {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Column(
            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Card(
                shape = bubbleShape,
                colors = CardDefaults.cardColors(containerColor = bubbleColor),
                elevation = CardDefaults.cardElevation(defaultElevation = if (isMine) 1.dp else 0.5.dp),
                modifier = Modifier
                    .clip(bubbleShape)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = onLongClick
                    )
                    .testTag("message_bubble_${message.id}")
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    if (message.forwarded && !message.deleted) {
                        Text(
                            text = strings.forwardedTag,
                            style = MaterialTheme.typography.labelSmall,
                            fontStyle = FontStyle.Italic,
                            color = extendedColors.goldAccent
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                    }

                    if (!message.replyToMessageId.isNullOrBlank() && !message.deleted) {
                        Surface(
                            color = if (isMine) Color.Black.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                        ) {
                            Row(modifier = Modifier.padding(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(28.dp)
                                        .background(extendedColors.goldAccent, RoundedCornerShape(2.dp))
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    if (!message.replyToSenderName.isNullOrBlank()) {
                                        Text(
                                            text = message.replyToSenderName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extendedColors.goldAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = message.replyToText.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = metaColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = if (message.deleted) strings.messageDeletedText else message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        fontStyle = if (message.deleted) FontStyle.Italic else FontStyle.Normal,
                        color = if (message.deleted) metaColor else textColor
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (message.edited && !message.deleted) {
                            Text(
                                text = strings.editedTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = metaColor
                            )
                        }
                        Text(
                            text = formatMessageTime(message.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = metaColor
                        )
                        if (isMine && !message.deleted) {
                            MessageStatusIcon(
                                status = MessageStatus.fromString(message.status),
                                tintDefault = metaColor
                            )
                        }
                    }
                }
            }

            if (message.reactions.isNotEmpty() && !message.deleted) {
                val grouped = message.reactions.values.groupingBy { it }.eachCount()
                Row(
                    modifier = Modifier.padding(top = 3.dp, start = 6.dp, end = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    grouped.forEach { (emoji, count) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            tonalElevation = 1.dp
                        ) {
                            Text(
                                text = if (count > 1) "$emoji $count" else emoji,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint)
        Spacer(modifier = Modifier.width(14.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@Composable
private fun PeerProfileDialog(
    peerName: String,
    peerPhoto: String?,
    peerProfile: PublicProfile?,
    isOnline: Boolean,
    onDismiss: () -> Unit
) {
    val strings = LocalSomChatStrings.current
    val extendedColors = LocalSomChatColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UserAvatar(
                    displayName = peerName,
                    photoUrl = peerPhoto,
                    size = 76.dp,
                    showOnlineDot = true,
                    isOnline = isOnline
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(text = peerName, style = MaterialTheme.typography.titleLarge)
                peerProfile?.username?.takeIf { it.isNotBlank() }?.let { uname ->
                    Text(
                        text = "@$uname",
                        style = MaterialTheme.typography.labelLarge,
                        color = extendedColors.goldAccent
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = peerProfile?.bio?.ifBlank { strings.bioPlaceholder } ?: strings.bioPlaceholder,
                    style = MaterialTheme.typography.bodyMedium
                )
                val statusText = when {
                    isOnline -> strings.onlineLabel
                    peerProfile?.showLastSeen == true && peerProfile.lastSeen != null ->
                        formatConversationTimestamp(peerProfile.lastSeen)
                    else -> strings.lastSeenHidden
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close)
            }
        }
    )
}
