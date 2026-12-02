package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.ChatRepository
import com.example.data.firebase.UserRepository
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.PublicProfile
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatViewModel(
    private val chatRepository: ChatRepository,
    private val userRepository: UserRepository,
    private val conversationId: String,
    val currentUserId: String,
    private val peerUid: String
) : ViewModel() {

    val conversationState: StateFlow<Conversation?> =
        chatRepository.observeConversation(conversationId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing conversation", firestoreError ?: error)
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = null
            )

    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        chatRepository.observeMessages(conversationId, currentUserId)
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing messages", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load messages"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val peerProfileState: StateFlow<PublicProfile?> =
        userRepository.observePublicProfile(peerUid)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing peer profile", firestoreError ?: error)
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = null
            )

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private var typingResetJob: Job? = null
    private var localTypingState = false

    fun clearError() {
        _actionError.value = null
    }

    fun markRead(conversation: Conversation, messages: List<ChatMessage>) {
        viewModelScope.launch {
            chatRepository.markConversationRead(conversation, messages)
        }
    }

    fun setTyping(conversation: Conversation, typing: Boolean) {
        if (!typing) typingResetJob?.cancel()
        if (localTypingState == typing) return
        localTypingState = typing
        viewModelScope.launch {
            chatRepository.setTyping(conversation, typing)
        }
    }

    fun onTypingChanged(conversation: Conversation, text: String) {
        typingResetJob?.cancel()
        if (text.isBlank()) {
            if (localTypingState) {
                localTypingState = false
                viewModelScope.launch { chatRepository.setTyping(conversation, false) }
            }
            return
        }
        if (!localTypingState) {
            localTypingState = true
            viewModelScope.launch { chatRepository.setTyping(conversation, true) }
        }
        typingResetJob = viewModelScope.launch {
            delay(3000L)
            if (localTypingState) {
                localTypingState = false
                chatRepository.setTyping(conversation, false)
            }
        }
    }

    fun sendMessage(
        conversation: Conversation,
        text: String,
        replyToMessage: ChatMessage? = null,
        replyToSenderName: String? = null
    ) {
        typingResetJob?.cancel()
        localTypingState = false
        viewModelScope.launch {
            chatRepository.sendMessage(
                conversation = conversation,
                text = text,
                replyToMessage = replyToMessage,
                replyToSenderName = replyToSenderName
            ).onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun forwardMessageTo(targetConversation: Conversation, text: String) {
        viewModelScope.launch {
            chatRepository.sendMessage(
                conversation = targetConversation,
                text = text,
                forwarded = true
            ).onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun editMessage(messageId: String, newText: String, isLastMessage: Boolean) {
        viewModelScope.launch {
            chatRepository.editMessage(conversationId, messageId, newText, isLastMessage)
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun softDeleteMessage(messageId: String, isLastMessage: Boolean, deletedPreview: String) {
        viewModelScope.launch {
            chatRepository.softDeleteMessage(conversationId, messageId, isLastMessage, deletedPreview)
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun toggleReaction(message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            chatRepository.toggleReaction(conversationId, message, emoji)
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    private companion object {
        const val TAG = "ChatViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
