package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.ChatRepository
import com.example.data.firebase.UserRepository
import com.example.model.Conversation
import com.example.model.PrivacyLevel
import com.example.model.PublicProfile
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.model.UserContact
import com.example.model.UsernameClaim
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val userRepository: UserRepository,
    private val chatRepository: ChatRepository,
    val currentUserId: String
) : ViewModel() {

    val userAccountState: StateFlow<UiState<UserAccount?>> =
        userRepository.observeUserAccount(currentUserId)
            .map<UserAccount?, UiState<UserAccount?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing user account", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load user profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        chatRepository.observeConversations(currentUserId)
            .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing conversations", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load conversations"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val contactsState: StateFlow<UiState<List<UserContact>>> =
        userRepository.observeContacts(currentUserId)
            .map<List<UserContact>, UiState<List<UserContact>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing contacts", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load contacts"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _searchResults = MutableStateFlow<List<UsernameClaim>>(emptyList())
    val searchResults: StateFlow<List<UsernameClaim>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _peerProfiles = MutableStateFlow<Map<String, PublicProfile>>(emptyMap())
    val peerProfiles: StateFlow<Map<String, PublicProfile>> = _peerProfiles.asStateFlow()

    fun clearError() {
        _actionError.value = null
    }

    fun setOnlinePresence(online: Boolean) {
        viewModelScope.launch {
            userRepository.updatePresence(online)
        }
    }

    suspend fun checkUsernameAvailable(username: String): Result<Boolean> {
        return userRepository.isUsernameAvailable(username)
    }

    suspend fun createProfile(
        displayName: String,
        username: String,
        bio: String,
        email: String,
        photoUrl: String?
    ): Result<Unit> {
        return userRepository.createProfile(displayName, username, bio, email, photoUrl)
    }

    suspend fun updateProfile(
        username: String,
        displayName: String,
        bio: String,
        photoUrl: String?
    ): Result<Unit> {
        return userRepository.updateProfile(username, displayName, bio, photoUrl)
    }

    fun searchUsers(prefix: String) {
        viewModelScope.launch {
            _isSearching.value = true
            val result = userRepository.searchUsersByUsername(prefix)
            _isSearching.value = false
            result.onSuccess { _searchResults.value = it }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun fetchPeerProfileIfNeeded(peerUid: String) {
        if (peerUid.isBlank() || _peerProfiles.value.containsKey(peerUid)) return
        viewModelScope.launch {
            userRepository.getPublicProfile(peerUid).onSuccess { profile ->
                if (profile != null) {
                    _peerProfiles.value = _peerProfiles.value + (peerUid to profile)
                }
            }
        }
    }

    fun addContact(claim: UsernameClaim) {
        viewModelScope.launch {
            userRepository.addContact(claim).onFailure {
                _actionError.value = it.localizedMessage
            }
        }
    }

    fun removeContact(contactUid: String) {
        viewModelScope.launch {
            userRepository.removeContact(contactUid).onFailure {
                _actionError.value = it.localizedMessage
            }
        }
    }

    suspend fun startDirectChat(
        currentUser: UserAccount,
        peerUid: String,
        peerName: String,
        peerPhoto: String?
    ): Result<String> {
        val expectedConvId = chatRepository.directConversationId(currentUser.userId, peerUid)
        val existingInMemory = (conversationsState.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == expectedConvId }
        if (existingInMemory != null) {
            return Result.success(existingInMemory.id)
        }
        val result = chatRepository.getOrCreateDirectConversation(
            currentUser = currentUser,
            peerUid = peerUid,
            peerDisplayName = peerName,
            peerPhotoUrl = peerPhoto
        )
        result.onFailure { _actionError.value = it.localizedMessage ?: "Failed to start conversation" }
        return result
    }

    fun updatePrivacySettings(
        lastSeen: PrivacyLevel,
        onlineStatus: PrivacyLevel,
        profilePhoto: PrivacyLevel,
        groupAdd: PrivacyLevel,
        privateNotifications: Boolean
    ) {
        viewModelScope.launch {
            userRepository.updatePrivacySettings(
                privacyLastSeen = lastSeen,
                privacyOnlineStatus = onlineStatus,
                privacyProfilePhoto = profilePhoto,
                privacyGroupAdd = groupAdd,
                privateNotifications = privateNotifications
            ).onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun toggleBlockUser(currentBlocked: List<String>, targetUid: String, block: Boolean) {
        viewModelScope.launch {
            userRepository.toggleBlockUser(currentBlocked, targetUid, block).onFailure {
                _actionError.value = it.localizedMessage
            }
        }
    }

    suspend fun deleteAccount(username: String): Result<Unit> {
        return userRepository.deleteAccountAndData(username)
    }

    private companion object {
        const val TAG = "MainViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
