package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.i18n.AppLanguage
import com.example.i18n.LocalSomChatStrings
import com.example.model.PrivacyLevel
import com.example.model.UserAccount
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalSomChatColors
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@Composable
fun SettingsTabScreen(
    currentUser: UserAccount,
    currentLanguage: AppLanguage,
    currentThemeMode: ThemeMode,
    viewModel: MainViewModel,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalSomChatStrings.current
    val extendedColors = LocalSomChatColors.current
    val scope = rememberCoroutineScope()

    var showEditProfile by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showBlockedDialog by remember { mutableStateOf(false) }
    var showStorageDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 580.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = strings.tabSettings,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(14.dp))

                // Profile Header Card
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            displayName = currentUser.displayName,
                            photoUrl = currentUser.photoUrl,
                            size = 62.dp,
                            showOnlineDot = true,
                            isOnline = currentUser.online
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentUser.displayName,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "@${currentUser.username}",
                                style = MaterialTheme.typography.labelLarge,
                                color = extendedColors.goldAccent
                            )
                            if (currentUser.bio.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = currentUser.bio,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }
                        IconButton(
                            onClick = { showEditProfile = true },
                            modifier = Modifier.testTag("edit_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = strings.settingsProfileEdit,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Preferences & Privacy Group
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        SettingsRow(
                            icon = Icons.Default.Lock,
                            title = strings.settingsPrivacy,
                            subtitle = "${strings.privacyLastSeenTitle}: ${privacyLabel(PrivacyLevel.fromString(currentUser.privacyLastSeen), strings)}",
                            onClick = { showPrivacyDialog = true },
                            testTag = "settings_privacy_row"
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 56.dp))
                        SettingsRow(
                            icon = Icons.Default.Notifications,
                            title = strings.settingsNotifications,
                            subtitle = if (currentUser.privateNotifications) strings.privateNotificationsTitle else strings.privacyEveryone,
                            onClick = { showPrivacyDialog = true },
                            testTag = "settings_notifications_row"
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 56.dp))
                        SettingsRow(
                            icon = Icons.Default.Language,
                            title = strings.settingsLanguage,
                            subtitle = currentLanguage.nativeName,
                            onClick = { showLanguageDialog = true },
                            testTag = "settings_language_row"
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 56.dp))
                        SettingsRow(
                            icon = Icons.Default.DarkMode,
                            title = strings.settingsTheme,
                            subtitle = when (currentThemeMode) {
                                ThemeMode.SYSTEM -> strings.themeSystem
                                ThemeMode.LIGHT -> strings.themeLight
                                ThemeMode.DARK -> strings.themeDark
                            },
                            onClick = { showThemeDialog = true },
                            testTag = "settings_theme_row"
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 56.dp))
                        SettingsRow(
                            icon = Icons.Default.Block,
                            title = strings.settingsBlockedUsers,
                            subtitle = "${currentUser.blockedUserIds.size}",
                            onClick = { showBlockedDialog = true },
                            testTag = "settings_blocked_row"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Storage, Help & About Group
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        SettingsRow(
                            icon = Icons.Default.Storage,
                            title = strings.settingsStorageData,
                            subtitle = strings.onlineLabel,
                            onClick = { showStorageDialog = true },
                            testTag = "settings_storage_row"
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 56.dp))
                        SettingsRow(
                            icon = Icons.AutoMirrored.Filled.HelpOutline,
                            title = strings.settingsHelpSupport,
                            subtitle = null,
                            onClick = { showHelpDialog = true },
                            testTag = "settings_help_row"
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 56.dp))
                        SettingsRow(
                            icon = Icons.Default.Info,
                            title = strings.settingsAbout,
                            subtitle = "SomChat v1.0",
                            onClick = { showAboutDialog = true },
                            testTag = "settings_about_row"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Account Actions
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        SettingsRow(
                            icon = Icons.AutoMirrored.Filled.Logout,
                            title = strings.settingsLogout,
                            subtitle = currentUser.email.takeIf { it.isNotBlank() },
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = { showLogoutDialog = true },
                            testTag = "settings_logout_row"
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 56.dp))
                        SettingsRow(
                            icon = Icons.Default.DeleteForever,
                            title = strings.settingsDeleteAccount,
                            subtitle = null,
                            tint = MaterialTheme.colorScheme.error,
                            onClick = {
                                deleteError = null
                                showDeleteAccountDialog = true
                            },
                            testTag = "settings_delete_account_row"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Edit Profile Dialog
    if (showEditProfile) {
        var name by remember { mutableStateOf(currentUser.displayName) }
        var bio by remember { mutableStateOf(currentUser.bio) }
        AlertDialog(
            onDismissRequest = { showEditProfile = false },
            title = { Text(strings.settingsProfileEdit) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 60) name = it },
                        label = { Text(strings.displayNameLabel) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { if (it.length <= 160) bio = it },
                        label = { Text(strings.bioLabel) },
                        maxLines = 3
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            scope.launch {
                                viewModel.updateProfile(
                                    username = currentUser.username,
                                    displayName = name,
                                    bio = bio,
                                    photoUrl = currentUser.photoUrl
                                )
                                showEditProfile = false
                            }
                        }
                    }
                ) {
                    Text(strings.saveEdit)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfile = false }) { Text(strings.cancel) }
            }
        )
    }

    // Language Selection Dialog
    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text(strings.settingsLanguage) },
            text = {
                Column {
                    AppLanguage.entries.forEach { lang ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectLanguage(lang)
                                    showLanguageDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = lang == currentLanguage,
                                onClick = {
                                    onSelectLanguage(lang)
                                    showLanguageDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = lang.nativeName, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text(strings.close) }
            }
        )
    }

    // Theme Selection Dialog
    if (showThemeDialog) {
        val options = listOf(
            ThemeMode.SYSTEM to strings.themeSystem,
            ThemeMode.LIGHT to strings.themeLight,
            ThemeMode.DARK to strings.themeDark
        )
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text(strings.settingsTheme) },
            text = {
                Column {
                    options.forEach { (mode, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectThemeMode(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = mode == currentThemeMode,
                                onClick = {
                                    onSelectThemeMode(mode)
                                    showThemeDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text(strings.close) }
            }
        )
    }

    // Privacy & Notifications Dialog
    if (showPrivacyDialog) {
        var lastSeen by remember { mutableStateOf(PrivacyLevel.fromString(currentUser.privacyLastSeen)) }
        var onlineStatus by remember { mutableStateOf(PrivacyLevel.fromString(currentUser.privacyOnlineStatus)) }
        var profilePhoto by remember { mutableStateOf(PrivacyLevel.fromString(currentUser.privacyProfilePhoto)) }
        var groupAdd by remember { mutableStateOf(PrivacyLevel.fromString(currentUser.privacyGroupAdd)) }
        var privateNotifs by remember { mutableStateOf(currentUser.privateNotifications) }

        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text(strings.settingsPrivacy) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PrivacyOptionSelector(
                        title = strings.privacyLastSeenTitle,
                        selected = lastSeen,
                        onSelect = { lastSeen = it }
                    )
                    PrivacyOptionSelector(
                        title = strings.privacyOnlineTitle,
                        selected = onlineStatus,
                        onSelect = { onlineStatus = it }
                    )
                    PrivacyOptionSelector(
                        title = strings.privacyPhotoTitle,
                        selected = profilePhoto,
                        onSelect = { profilePhoto = it }
                    )
                    PrivacyOptionSelector(
                        title = strings.privacyGroupAddTitle,
                        selected = groupAdd,
                        onSelect = { groupAdd = it }
                    )
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.privateNotificationsTitle, style = MaterialTheme.typography.titleSmall)
                            Text(
                                strings.privateNotificationsDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = privateNotifs,
                            onCheckedChange = { privateNotifs = it }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updatePrivacySettings(
                            lastSeen = lastSeen,
                            onlineStatus = onlineStatus,
                            profilePhoto = profilePhoto,
                            groupAdd = groupAdd,
                            privateNotifications = privateNotifs
                        )
                        showPrivacyDialog = false
                    }
                ) {
                    Text(strings.confirm)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    // Blocked Users Dialog
    if (showBlockedDialog) {
        AlertDialog(
            onDismissRequest = { showBlockedDialog = false },
            title = { Text(strings.settingsBlockedUsers) },
            text = {
                if (currentUser.blockedUserIds.isEmpty()) {
                    Text(strings.noBlockedUsers)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        currentUser.blockedUserIds.forEach { blockedUid ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = blockedUid.take(16) + "...",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                TextButton(
                                    onClick = {
                                        viewModel.toggleBlockUser(currentUser.blockedUserIds, blockedUid, false)
                                    }
                                ) {
                                    Text(strings.unblock)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBlockedDialog = false }) { Text(strings.close) }
            }
        )
    }

    // Info Dialogs
    if (showStorageDialog) {
        InfoDialog(strings.settingsStorageData, strings.storageDataBody) { showStorageDialog = false }
    }
    if (showHelpDialog) {
        InfoDialog(strings.settingsHelpSupport, strings.helpSupportBody) { showHelpDialog = false }
    }
    if (showAboutDialog) {
        InfoDialog(strings.settingsAbout, strings.aboutSomChatBody) { showAboutDialog = false }
    }

    // Logout Confirm Dialog
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text(strings.logoutConfirmTitle) },
            text = { Text(strings.logoutConfirmBody) },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    }
                ) {
                    Text(strings.settingsLogout)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    // Delete Account Dialog
    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text(strings.deleteAccountTitle) },
            text = {
                Column {
                    Text(strings.deleteAccountBody)
                    if (deleteError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = deleteError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        scope.launch {
                            viewModel.deleteAccount(currentUser.username)
                                .onSuccess { showDeleteAccountDialog = false }
                                .onFailure { deleteError = it.localizedMessage ?: strings.errorGeneric }
                        }
                    }
                ) {
                    Text(strings.deleteAccountAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (tint == MaterialTheme.colorScheme.onSurface) MaterialTheme.colorScheme.primary else tint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = tint)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PrivacyOptionSelector(
    title: String,
    selected: PrivacyLevel,
    onSelect: (PrivacyLevel) -> Unit
) {
    val strings = LocalSomChatStrings.current
    Column {
        Text(text = title, style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PrivacyLevel.entries.forEach { level ->
                val isSelected = level == selected
                TextButton(
                    onClick = { onSelect(level) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        }
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = privacyLabel(level, strings),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun privacyLabel(level: PrivacyLevel, strings: com.example.i18n.SomChatStrings): String = when (level) {
    PrivacyLevel.EVERYONE -> strings.privacyEveryone
    PrivacyLevel.CONTACTS -> strings.privacyContacts
    PrivacyLevel.NOBODY -> strings.privacyNobody
}

@Composable
private fun InfoDialog(title: String, body: String, onDismiss: () -> Unit) {
    val strings = LocalSomChatStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.close) }
        }
    )
}
