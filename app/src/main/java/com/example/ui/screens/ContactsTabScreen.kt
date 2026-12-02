package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalSomChatStrings
import com.example.model.UiState
import com.example.model.UserContact
import com.example.model.UsernameClaim
import com.example.ui.components.CenteredLoadingBox
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.SomChatSearchBar
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalSomChatColors
import kotlinx.coroutines.delay

@Composable
fun ContactsTabScreen(
    contactsState: UiState<List<UserContact>>,
    searchResults: List<UsernameClaim>,
    isSearching: Boolean,
    isStartingChat: Boolean = false,
    onSearchUsernames: (String) -> Unit,
    onStartChat: (uid: String, displayName: String, photoUrl: String?) -> Unit,
    onAddContact: (UsernameClaim) -> Unit,
    onRemoveContact: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalSomChatStrings.current
    val extendedColors = LocalSomChatColors.current
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            if (searchResults.isEmpty()) {
                onSearchUsernames("")
            }
        } else {
            delay(160L)
            onSearchUsernames(searchQuery)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = strings.tabContacts,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))

            SomChatSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = strings.searchByUsernamePlaceholder,
                testTag = "contacts_search_bar"
            )

            if (isStartingChat) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = strings.contactsPermissionNoticeTitle,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = strings.contactsPermissionNoticeTitle,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = strings.contactsPermissionNoticeBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Saved Contacts Section
                when (contactsState) {
                    is UiState.Loading -> item { CenteredLoadingBox() }
                    is UiState.Error -> item { ErrorStateCard(message = contactsState.message) }
                    is UiState.Success -> {
                        val contacts = contactsState.data
                        if (contacts.isNotEmpty()) {
                            item {
                                Text(
                                    text = strings.savedContactsTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                            items(contacts, key = { "saved_${it.contactUid}" }) { contact ->
                                ContactCard(
                                    displayName = contact.displayName,
                                    username = contact.username,
                                    photoUrl = contact.photoUrl,
                                    isSavedContact = true,
                                    actionsEnabled = !isStartingChat,
                                    onMessageClick = {
                                        onStartChat(contact.contactUid, contact.displayName, contact.photoUrl)
                                    },
                                    onSecondaryClick = { onRemoveContact(contact.contactUid) }
                                )
                            }
                        }

                        // Directory Search Results
                        val savedUids = contacts.map { it.contactUid }.toSet()
                        val filteredDirectory = searchResults.filter { it.userId !in savedUids }

                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.searchResultsTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = extendedColors.goldAccent
                                )
                                IconButton(
                                    onClick = { onSearchUsernames(searchQuery) },
                                    enabled = !isSearching,
                                    modifier = Modifier.testTag("refresh_directory_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = strings.retry,
                                        tint = extendedColors.goldAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        if (isSearching) {
                            item { CenteredLoadingBox() }
                        } else if (filteredDirectory.isEmpty() && contacts.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.Contacts,
                                    title = strings.noContactsTitle,
                                    subtitle = strings.noContactsSubtitle
                                )
                            }
                        } else if (filteredDirectory.isEmpty()) {
                            item {
                                Text(
                                    text = strings.noSearchResults,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        } else {
                            items(filteredDirectory, key = { "dir_${it.userId}" }) { claim ->
                                ContactCard(
                                    displayName = claim.displayName,
                                    username = claim.username,
                                    photoUrl = claim.photoUrl,
                                    isSavedContact = false,
                                    actionsEnabled = !isStartingChat,
                                    onMessageClick = {
                                        onStartChat(claim.userId, claim.displayName, claim.photoUrl)
                                    },
                                    onSecondaryClick = { onAddContact(claim) }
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
private fun ContactCard(
    displayName: String,
    username: String,
    photoUrl: String?,
    isSavedContact: Boolean,
    actionsEnabled: Boolean,
    onMessageClick: () -> Unit,
    onSecondaryClick: () -> Unit
) {
    val strings = LocalSomChatStrings.current
    val extendedColors = LocalSomChatColors.current

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                displayName = displayName,
                photoUrl = photoUrl,
                size = 48.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "@$username",
                    style = MaterialTheme.typography.bodySmall,
                    color = extendedColors.goldAccent
                )
            }
            IconButton(
                onClick = onSecondaryClick,
                enabled = actionsEnabled,
                modifier = Modifier.testTag("contact_toggle_${username}")
            ) {
                Icon(
                    imageVector = if (isSavedContact) Icons.Default.DeleteOutline else Icons.Default.PersonAdd,
                    contentDescription = if (isSavedContact) strings.removeContact else strings.addContact,
                    tint = if (isSavedContact) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onMessageClick,
                enabled = actionsEnabled,
                modifier = Modifier.testTag("contact_message_${username}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = strings.messageUser,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
