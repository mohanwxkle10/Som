package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalSomChatStrings
import com.example.model.Conversation
import com.example.model.MessageStatus
import com.example.model.PublicProfile
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.ui.components.CenteredLoadingBox
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.MessageStatusIcon
import com.example.ui.components.SomChatLogo
import com.example.ui.components.SomChatSearchBar
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatConversationTimestamp
import com.example.ui.theme.LocalSomChatColors

@Composable
fun ChatsTabScreen(
    currentUser: UserAccount,
    conversationsState: UiState<List<Conversation>>,
    peerProfiles: Map<String, PublicProfile>,
    onRequestPeerProfile: (String) -> Unit,
    onOpenConversation: (conversationId: String, peerUid: String) -> Unit,
    onNewChatClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalSomChatStrings.current
    val extendedColors = LocalSomChatColors.current
    var searchQuery by remember { mutableStateOf("") }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewChatClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("new_chat_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.AddComment,
                    contentDescription = strings.newChat
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SomChatLogo(size = 38.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = strings.appName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "@${currentUser.username}",
                            style = MaterialTheme.typography.labelMedium,
                            color = extendedColors.goldAccent
                        )
                    }
                }
                UserAvatar(
                    displayName = currentUser.displayName,
                    photoUrl = currentUser.photoUrl,
                    size = 42.dp,
                    showOnlineDot = true,
                    isOnline = currentUser.online
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            SomChatSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = strings.searchChatsPlaceholder,
                testTag = "chats_search_bar"
            )

            Spacer(modifier = Modifier.height(14.dp))

            when (conversationsState) {
                is UiState.Loading -> CenteredLoadingBox()
                is UiState.Error -> ErrorStateCard(message = conversationsState.message)
                is UiState.Success -> {
                    val conversations = conversationsState.data
                    val filtered = remember(conversations, searchQuery, currentUser.userId) {
                        val q = searchQuery.trim().lowercase()
                        if (q.isEmpty()) conversations
                        else conversations.filter { conv ->
                            val peerUid = conv.participantUids.firstOrNull { it != currentUser.userId }.orEmpty()
                            val peerName = conv.participantNames[peerUid].orEmpty().lowercase()
                            peerName.contains(q) || conv.lastMessageText.lowercase().contains(q)
                        }
                    }

                    if (conversations.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 24.dp)
                        ) {
                            EmptyStateCard(
                                icon = Icons.Default.ChatBubbleOutline,
                                title = strings.noChatsTitle,
                                subtitle = strings.noChatsSubtitle,
                                actionLabel = strings.startNewChatButton,
                                onActionClick = onNewChatClick
                            )
                        }
                    } else if (filtered.isEmpty()) {
                        Text(
                            text = strings.noSearchResults,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 24.dp)
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filtered, key = { it.id }) { conv ->
                                val peerUid = conv.participantUids.firstOrNull { it != currentUser.userId }.orEmpty()
                                LaunchedEffect(peerUid) {
                                    onRequestPeerProfile(peerUid)
                                }
                                val peerProfile = peerProfiles[peerUid]
                                val peerName = peerProfile?.displayName
                                    ?: conv.participantNames[peerUid]
                                    ?: "SomChat User"
                                val peerPhoto = if (peerProfile?.showProfilePhoto == false) {
                                    null
                                } else {
                                    peerProfile?.photoUrl ?: conv.participantPhotos?.get(peerUid)
                                }
                                val peerOnline = peerProfile?.showOnlineStatus == true && peerProfile.online
                                val isPeerTyping = peerUid in conv.typingUids
                                val unreadCount = conv.unreadCounts[currentUser.userId] ?: 0L

                                ConversationRow(
                                    peerName = peerName,
                                    peerPhoto = peerPhoto,
                                    isOnline = peerOnline,
                                    isTyping = isPeerTyping,
                                    conversation = conv,
                                    currentUserId = currentUser.userId,
                                    unreadCount = unreadCount,
                                    onClick = { onOpenConversation(conv.id, peerUid) }
                                )
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                    modifier = Modifier.padding(start = 72.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationRow(
    peerName: String,
    peerPhoto: String?,
    isOnline: Boolean,
    isTyping: Boolean,
    conversation: Conversation,
    currentUserId: String,
    unreadCount: Long,
    onClick: () -> Unit
) {
    val strings = LocalSomChatStrings.current
    val extendedColors = LocalSomChatColors.current
    val isMine = conversation.lastMessageSenderId == currentUserId

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("conversation_item_${conversation.id}"),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                displayName = peerName,
                photoUrl = peerPhoto,
                size = 54.dp,
                showOnlineDot = true,
                isOnline = isOnline
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = peerName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatConversationTimestamp(conversation.lastMessageAt ?: conversation.updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unreadCount > 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isTyping) {
                            Text(
                                text = strings.typingIndicator,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        } else {
                            if (isMine && conversation.lastMessageText.isNotEmpty()) {
                                MessageStatusIcon(
                                    status = MessageStatus.fromString(conversation.lastMessageStatus),
                                    tintDefault = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text(
                                text = conversation.lastMessageText.ifBlank { strings.sayHelloHint },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (unreadCount > 0) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = if (unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (unreadCount > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(extendedColors.goldAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
