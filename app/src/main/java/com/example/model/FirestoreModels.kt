package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PrivacyLevel {
    EVERYONE,
    CONTACTS,
    NOBODY;

    companion object {
        fun fromString(raw: String?): PrivacyLevel =
            entries.firstOrNull { it.name == raw } ?: EVERYONE
    }
}

enum class MessageStatus {
    SENT,
    DELIVERED,
    READ;

    companion object {
        fun fromString(raw: String?): MessageStatus =
            entries.firstOrNull { it.name == raw } ?: SENT
    }
}

enum class ConversationType {
    DIRECT,
    GROUP;

    companion object {
        fun fromString(raw: String?): ConversationType =
            entries.firstOrNull { it.name == raw } ?: DIRECT
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val email: String = "",
    val bio: String = "",
    val photoUrl: String? = null,
    val online: Boolean = false,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    val privacyLastSeen: String = PrivacyLevel.EVERYONE.name,
    val privacyOnlineStatus: String = PrivacyLevel.EVERYONE.name,
    val privacyProfilePhoto: String = PrivacyLevel.EVERYONE.name,
    val privacyGroupAdd: String = PrivacyLevel.EVERYONE.name,
    val privateNotifications: Boolean = false,
    val blockedUserIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val photoUrl: String? = null,
    val online: Boolean = false,
    val showOnlineStatus: Boolean = true,
    val showLastSeen: Boolean = true,
    val showProfilePhoto: Boolean = true,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UsernameClaim(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserContact(
    @DocumentId val id: String = "",
    val contactUid: String = "",
    val username: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val conversationType: String = ConversationType.DIRECT.name,
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantPhotos: Map<String, String>? = null,
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    val lastMessageStatus: String = MessageStatus.SENT.name,
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val unreadCounts: Map<String, Long> = emptyMap(),
    val typingUids: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val participantUids: List<String> = emptyList(),
    val text: String = "",
    val messageType: String = "TEXT",
    val status: String = MessageStatus.SENT.name,
    val replyToMessageId: String? = null,
    val replyToText: String? = null,
    val replyToSenderName: String? = null,
    val forwarded: Boolean = false,
    val edited: Boolean = false,
    val deleted: Boolean = false,
    val reactions: Map<String, String> = emptyMap(),
    val readBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
