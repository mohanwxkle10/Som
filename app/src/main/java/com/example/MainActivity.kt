package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.ChatRepository
import com.example.data.firebase.UserRepository
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.signOutUser
import com.example.data.preferences.LocalSettings
import com.example.data.preferences.SettingsPreferences
import com.example.i18n.AppLanguage
import com.example.i18n.LocalSomChatStrings
import com.example.i18n.stringsForLanguage
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.ui.components.CenteredLoadingBox
import com.example.ui.components.ErrorStateCard
import com.example.ui.screens.CallsTabScreen
import com.example.ui.screens.ChatRoomScreen
import com.example.ui.screens.ChatsTabScreen
import com.example.ui.screens.ContactsTabScreen
import com.example.ui.screens.OnboardingAuthScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.SettingsTabScreen
import com.example.ui.screens.StatusTabScreen
import com.example.ui.theme.SomChatTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class SomChatTab {
    CHATS, CALLS, STATUS, CONTACTS, SETTINGS
}

private data class ActiveChatRoute(
    val conversationId: String,
    val peerUid: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SomChatRoot()
        }
    }
}

@Composable
fun SomChatRoot(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsPrefs = remember(context) { SettingsPreferences(context.applicationContext) }
    val localSettings by settingsPrefs.settingsFlow.collectAsStateWithLifecycle(initialValue = LocalSettings())

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val strings = remember(localSettings.language) { stringsForLanguage(localSettings.language) }

    CompositionLocalProviderRoot(
        language = localSettings.language,
        themeMode = localSettings.themeMode,
        strings = strings
    ) {
        val user = currentUser
        if (user == null) {
            OnboardingAuthScreen(
                selectedLanguage = localSettings.language,
                onSelectLanguage = { lang -> scope.launch { settingsPrefs.setLanguage(lang) } },
                onAuthSuccess = {}
            )
        } else {
            key(user.uid) {
                AuthenticatedSomChatHost(
                    firebaseUser = user,
                    currentLanguage = localSettings.language,
                    currentThemeMode = localSettings.themeMode,
                    onSelectLanguage = { lang -> scope.launch { settingsPrefs.setLanguage(lang) } },
                    onSelectThemeMode = { mode -> scope.launch { settingsPrefs.setThemeMode(mode) } }
                )
            }
        }
    }
}

@Composable
private fun CompositionLocalProviderRoot(
    language: AppLanguage,
    themeMode: ThemeMode,
    strings: com.example.i18n.SomChatStrings,
    content: @Composable () -> Unit
) {
    androidx.compose.runtime.CompositionLocalProvider(
        LocalSomChatStrings provides strings,
        LocalLayoutDirection provides language.layoutDirection
    ) {
        SomChatTheme(themeMode = themeMode, content = content)
    }
}

@Composable
private fun AuthenticatedSomChatHost(
    firebaseUser: FirebaseUser,
    currentLanguage: AppLanguage,
    currentThemeMode: ThemeMode,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val mainViewModel: MainViewModel = viewModel(
        key = firebaseUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                MainViewModel(
                    userRepository = UserRepository(db),
                    chatRepository = ChatRepository(db),
                    currentUserId = firebaseUser.uid
                )
            }
        }
    )

    val userAccountState by mainViewModel.userAccountState.collectAsStateWithLifecycle()

    when (val accountState = userAccountState) {
        is UiState.Loading -> {
            Scaffold { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    CenteredLoadingBox()
                }
            }
        }
        is UiState.Error -> {
            Scaffold { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp)) {
                    ErrorStateCard(message = accountState.message)
                }
            }
        }
        is UiState.Success -> {
            val account = accountState.data
            if (account == null) {
                ProfileSetupScreen(
                    firebaseUser = firebaseUser,
                    viewModel = mainViewModel
                )
            } else {
                SomChatMainShell(
                    currentUser = account,
                    mainViewModel = mainViewModel,
                    currentLanguage = currentLanguage,
                    currentThemeMode = currentThemeMode,
                    onSelectLanguage = onSelectLanguage,
                    onSelectThemeMode = onSelectThemeMode,
                    onLogout = {
                        scope.launch {
                            mainViewModel.setOnlinePresence(false)
                            signOutUser(credentialManager, scope)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SomChatMainShell(
    currentUser: UserAccount,
    mainViewModel: MainViewModel,
    currentLanguage: AppLanguage,
    currentThemeMode: ThemeMode,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onLogout: () -> Unit
) {
    val strings = LocalSomChatStrings.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(SomChatTab.CHATS) }
    var activeChat by remember { mutableStateOf<ActiveChatRoute?>(null) }
    var isStartingChat by remember { mutableStateOf(false) }

    val conversationsState by mainViewModel.conversationsState.collectAsStateWithLifecycle()
    val contactsState by mainViewModel.contactsState.collectAsStateWithLifecycle()
    val searchResults by mainViewModel.searchResults.collectAsStateWithLifecycle()
    val isSearching by mainViewModel.isSearching.collectAsStateWithLifecycle()
    val peerProfiles by mainViewModel.peerProfiles.collectAsStateWithLifecycle()
    val actionError by mainViewModel.actionError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionError) {
        val err = actionError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(err)
        mainViewModel.clearError()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, currentUser.userId) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mainViewModel.setOnlinePresence(true)
                Lifecycle.Event.ON_STOP -> mainViewModel.setOnlinePresence(false)
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val totalUnread = remember(conversations, currentUser.userId) {
        conversations.sumOf { (it.unreadCounts[currentUser.userId] ?: 0L).toInt() }
    }

    val currentChat = activeChat
    if (currentChat != null) {
        BackHandler { activeChat = null }
        val chatViewModel: ChatViewModel = viewModel(
            key = "${currentUser.userId}_${currentChat.conversationId}",
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    val dbId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(dbId)
                    ChatViewModel(
                        chatRepository = ChatRepository(db),
                        userRepository = UserRepository(db),
                        conversationId = currentChat.conversationId,
                        currentUserId = currentUser.userId,
                        peerUid = currentChat.peerUid
                    )
                }
            }
        )
        ChatRoomScreen(
            currentUser = currentUser,
            peerUid = currentChat.peerUid,
            allConversations = conversations,
            chatViewModel = chatViewModel,
            onToggleBlock = { targetUid, block ->
                mainViewModel.toggleBlockUser(currentUser.blockedUserIds, targetUid, block)
            },
            onBack = { activeChat = null }
        )
        return
    }

    if (selectedTab != SomChatTab.CHATS) {
        BackHandler { selectedTab = SomChatTab.CHATS }
    }

    val tabs = listOf(
        Triple(SomChatTab.CHATS, strings.tabChats, Icons.Filled.ChatBubble to Icons.Outlined.ChatBubbleOutline),
        Triple(SomChatTab.CALLS, strings.tabCalls, Icons.Filled.Call to Icons.Outlined.Call),
        Triple(SomChatTab.STATUS, strings.tabStatus, Icons.Filled.AutoAwesome to Icons.Outlined.AutoAwesome),
        Triple(SomChatTab.CONTACTS, strings.tabContacts, Icons.Filled.Contacts to Icons.Outlined.Contacts),
        Triple(SomChatTab.SETTINGS, strings.tabSettings, Icons.Filled.Settings to Icons.Outlined.Settings)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        tabs.forEach { (tab, label, icons) ->
                            val selected = tab == selectedTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    if (tab == SomChatTab.CHATS && totalUnread > 0) {
                                        BadgedBox(badge = { Badge { Text(totalUnread.toString()) } }) {
                                            Icon(
                                                imageVector = if (selected) icons.first else icons.second,
                                                contentDescription = label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) icons.first else icons.second,
                                            contentDescription = label
                                        )
                                    }
                                },
                                label = { Text(text = label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        tabs.forEach { (tab, label, icons) ->
                            val selected = tab == selectedTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        SomChatTab.CHATS -> ChatsTabScreen(
                            currentUser = currentUser,
                            conversationsState = conversationsState,
                            peerProfiles = peerProfiles,
                            onRequestPeerProfile = { mainViewModel.fetchPeerProfileIfNeeded(it) },
                            onOpenConversation = { convId, peerUid ->
                                activeChat = ActiveChatRoute(convId, peerUid)
                            },
                            onNewChatClick = { selectedTab = SomChatTab.CONTACTS }
                        )
                        SomChatTab.CALLS -> CallsTabScreen()
                        SomChatTab.STATUS -> StatusTabScreen()
                        SomChatTab.CONTACTS -> ContactsTabScreen(
                            contactsState = contactsState,
                            searchResults = searchResults,
                            isSearching = isSearching,
                            isStartingChat = isStartingChat,
                            onSearchUsernames = { mainViewModel.searchUsers(it) },
                            onStartChat = { peerUid, peerName, peerPhoto ->
                                if (!isStartingChat) {
                                    scope.launch {
                                        isStartingChat = true
                                        try {
                                            mainViewModel.startDirectChat(currentUser, peerUid, peerName, peerPhoto)
                                                .onSuccess { convId ->
                                                    activeChat = ActiveChatRoute(convId, peerUid)
                                                }
                                        } finally {
                                            isStartingChat = false
                                        }
                                    }
                                }
                            },
                            onAddContact = { mainViewModel.addContact(it) },
                            onRemoveContact = { mainViewModel.removeContact(it) }
                        )
                        SomChatTab.SETTINGS -> SettingsTabScreen(
                            currentUser = currentUser,
                            currentLanguage = currentLanguage,
                            currentThemeMode = currentThemeMode,
                            viewModel = mainViewModel,
                            onSelectLanguage = onSelectLanguage,
                            onSelectThemeMode = onSelectThemeMode,
                            onLogout = onLogout
                        )
                    }
                }
            }
        }
    }
}
