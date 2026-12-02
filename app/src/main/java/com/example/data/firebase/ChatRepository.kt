package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.ConversationType
import com.example.model.MessageStatus
import com.example.model.UserAccount
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun directConversationId(uid1: String, uid2: String): String {
        return listOf(uid1, uid2).sorted().joinToString("_")
    }

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "conversations"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { conv ->
                            (conv.lastMessageAt ?: conv.updatedAt ?: conv.createdAt ?: Timestamp(0, 0)).toDate().time
                        }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeConversation(conversationId: String): Flow<Conversation?> = flow {
        if (conversationId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "conversations/$conversationId"
        emitAll(
            db.collection("conversations").document(conversationId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(conversationId: String, userId: String): Flow<List<ChatMessage>> = flow {
        if (conversationId.isBlank() || userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId)
                .collection("messages")
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { msg -> msg.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getOrCreateDirectConversation(
        currentUser: UserAccount,
        peerUid: String,
        peerDisplayName: String,
        peerPhotoUrl: String?
    ): Result<String> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            check(uid == currentUser.userId) { "Signed-in user mismatch" }
            require(peerUid.isNotBlank() && peerUid != uid) { "Invalid peer UID" }

            val convId = directConversationId(uid, peerUid)
            val convRef = db.collection("conversations").document(convId)
            path = convRef.path

            val existing = convRef.get().await()
            if (!existing.exists()) {
                val participants = listOf(uid, peerUid).sorted()
                val names = mapOf(
                    uid to currentUser.displayName.take(60),
                    peerUid to peerDisplayName.ifBlank { "SomChat User" }.take(60)
                )
                val photos = buildMap<String, String> {
                    currentUser.photoUrl?.takeIf { it.isNotBlank() }?.let { put(uid, it) }
                    peerPhotoUrl?.takeIf { it.isNotBlank() }?.let { put(peerUid, it) }
                }
                val unread = mapOf(uid to 0L, peerUid to 0L)

                val payload = buildMap<String, Any> {
                    put("conversationType", ConversationType.DIRECT.name)
                    put("participantUids", participants)
                    put("participantNames", names)
                    if (photos.isNotEmpty()) put("participantPhotos", photos)
                    put("lastMessageText", "")
                    put("lastMessageSenderId", "")
                    put("lastMessageStatus", MessageStatus.SENT.name)
                    put("unreadCounts", unread)
                    put("typingUids", emptyList<String>())
                    put("createdBy", uid)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                convRef.set(payload).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversation: Conversation,
        text: String,
        replyToMessage: ChatMessage? = null,
        replyToSenderName: String? = null,
        forwarded: Boolean = false
    ): Result<Unit> {
        val cleanText = text.trim().take(4000)
        var path = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            require(cleanText.isNotEmpty()) { "Message text cannot be empty" }
            require(conversation.id.isNotBlank()) { "Conversation ID missing" }

            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()
            path = msgRef.path

            val msgPayload = buildMap<String, Any> {
                put("conversationId", conversation.id)
                put("senderId", uid)
                put("participantUids", conversation.participantUids)
                put("text", cleanText)
                put("messageType", "TEXT")
                put("status", MessageStatus.SENT.name)
                replyToMessage?.let { reply ->
                    put("replyToMessageId", reply.id)
                    put("replyToText", reply.text.take(500))
                    replyToSenderName?.takeIf { it.isNotBlank() }?.let {
                        put("replyToSenderName", it.take(60))
                    }
                }
                put("forwarded", forwarded)
                put("edited", false)
                put("deleted", false)
                put("reactions", emptyMap<String, String>())
                put("readBy", listOf(uid))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val updatedUnread = conversation.unreadCounts.toMutableMap()
            conversation.participantUids.forEach { participantUid ->
                if (participantUid == uid) {
                    updatedUnread[participantUid] = 0L
                } else {
                    updatedUnread[participantUid] = (updatedUnread[participantUid] ?: 0L) + 1L
                }
            }
            val updatedTyping = conversation.typingUids.filterNot { it == uid }

            val convUpdate = mapOf(
                "lastMessageText" to cleanText.take(500),
                "lastMessageSenderId" to uid,
                "lastMessageStatus" to MessageStatus.SENT.name,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to updatedUnread,
                "typingUids" to updatedTyping,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(convRef, convUpdate)
            batch.commit().await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun editMessage(
        conversationId: String,
        messageId: String,
        newText: String,
        isLastMessage: Boolean
    ): Result<Unit> {
        val cleanText = newText.trim().take(4000)
        var path = "conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            require(cleanText.isNotEmpty()) { "Message text cannot be empty" }
            val convRef = db.collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document(messageId)
            path = msgRef.path

            val batch = db.batch()
            batch.update(
                msgRef,
                mapOf(
                    "text" to cleanText,
                    "edited" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (isLastMessage) {
                batch.update(
                    convRef,
                    mapOf(
                        "lastMessageText" to cleanText.take(500),
                        "lastMessageSenderId" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun softDeleteMessage(
        conversationId: String,
        messageId: String,
        isLastMessage: Boolean,
        deletedPreviewLabel: String
    ): Result<Unit> {
        var path = "conversations/$conversationId/messages/$messageId"
        return try {
            requireUserId()
            val convRef = db.collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document(messageId)
            path = msgRef.path

            val batch = db.batch()
            batch.update(
                msgRef,
                mapOf(
                    "text" to "",
                    "deleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (isLastMessage) {
                batch.update(
                    convRef,
                    mapOf(
                        "lastMessageText" to deletedPreviewLabel.take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(
        conversationId: String,
        message: ChatMessage,
        emoji: String
    ): Result<Unit> {
        var path = "conversations/$conversationId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            val msgRef = db.collection("conversations").document(conversationId)
                .collection("messages").document(message.id)
            path = msgRef.path

            val updatedReactions = message.reactions.toMutableMap()
            if (updatedReactions[uid] == emoji) {
                updatedReactions.remove(uid)
            } else {
                updatedReactions[uid] = emoji
            }

            msgRef.update(
                mapOf(
                    "reactions" to updatedReactions,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(
        conversation: Conversation,
        messages: List<ChatMessage>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val convRef = db.collection("conversations").document(conversation.id)
        return try {
            val unreadIncoming = messages.filter { it.senderId != uid && uid !in it.readBy }
            val myUnread = conversation.unreadCounts[uid] ?: 0L
            if (unreadIncoming.isEmpty() && myUnread == 0L) {
                return Result.success(Unit)
            }

            val batch = db.batch()
            unreadIncoming.take(40).forEach { msg ->
                val msgRef = convRef.collection("messages").document(msg.id)
                batch.update(
                    msgRef,
                    mapOf(
                        "status" to MessageStatus.READ.name,
                        "readBy" to (msg.readBy + uid).distinct().take(50),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val updatedUnread = conversation.unreadCounts.toMutableMap()
            updatedUnread[uid] = 0L

            val convUpdate = buildMap<String, Any> {
                put("unreadCounts", updatedUnread)
                if (conversation.lastMessageSenderId.isNotBlank() && conversation.lastMessageSenderId != uid) {
                    put("lastMessageStatus", MessageStatus.READ.name)
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            batch.update(convRef, convUpdate)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun setTyping(conversation: Conversation, typing: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val currentlyTyping = uid in conversation.typingUids
        if (typing == currentlyTyping) return Result.success(Unit)

        val convRef = db.collection("conversations").document(conversation.id)
        return try {
            val updatedTyping = if (typing) {
                (conversation.typingUids + uid).distinct().take(50)
            } else {
                conversation.typingUids.filterNot { it == uid }
            }
            convRef.update(
                mapOf(
                    "typingUids" to updatedTyping,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }
}
