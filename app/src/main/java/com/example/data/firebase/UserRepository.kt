package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.model.PrivacyLevel
import com.example.model.PublicProfile
import com.example.model.UserAccount
import com.example.model.UserContact
import com.example.model.UsernameClaim
import com.google.firebase.Firebase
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

class UserRepository(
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

    fun observeUserAccount(userId: String): Flow<UserAccount?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePublicProfile(userId: String): Flow<PublicProfile?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "publicProfiles/$userId"
        emitAll(
            db.collection("publicProfiles").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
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

    suspend fun getPublicProfile(userId: String): Result<PublicProfile?> {
        val path = "publicProfiles/$userId"
        return try {
            requireUserId()
            require(userId.isNotBlank()) { "User ID must not be blank" }
            val snap = db.collection("publicProfiles").document(userId).get().await()
            val profile = if (snap.exists()) {
                snap.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeContacts(userId: String): Flow<List<UserContact>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/contacts"
        emitAll(
            db.collection("users").document(userId).collection("contacts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(UserContact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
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

    suspend fun isUsernameAvailable(rawUsername: String): Result<Boolean> {
        val username = rawUsername.trim().lowercase()
        val path = "usernames/$username"
        return try {
            requireUserId()
            if (!USERNAME_REGEX.matches(username)) {
                return Result.success(false)
            }
            val snap = db.collection("usernames").document(username).get().await()
            Result.success(!snap.exists())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun createProfile(
        displayName: String,
        rawUsername: String,
        bio: String,
        email: String,
        photoUrl: String?
    ): Result<Unit> {
        val cleanName = displayName.trim().take(60)
        val username = rawUsername.trim().lowercase()
        val cleanBio = bio.trim().take(160)
        val cleanEmail = email.trim().take(254)
        val cleanPhoto = photoUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(1000)

        var path = "users"
        return try {
            val uid = requireUserId()
            require(cleanName.isNotEmpty()) { "Display name required" }
            require(USERNAME_REGEX.matches(username)) { "Invalid username format" }

            val userRef = db.collection("users").document(uid)
            val publicRef = db.collection("publicProfiles").document(uid)
            val usernameRef = db.collection("usernames").document(username)
            path = userRef.path

            db.runTransaction { tx ->
                val existingClaim = tx.get(usernameRef)
                if (existingClaim.exists() && existingClaim.getString("userId") != uid) {
                    throw IllegalStateException("USERNAME_TAKEN")
                }

                val accountMap = buildMap<String, Any> {
                    put("userId", uid)
                    put("username", username)
                    put("displayName", cleanName)
                    put("email", cleanEmail)
                    put("bio", cleanBio)
                    if (cleanPhoto != null) put("photoUrl", cleanPhoto)
                    put("online", true)
                    put("lastSeen", FieldValue.serverTimestamp())
                    put("privacyLastSeen", PrivacyLevel.EVERYONE.name)
                    put("privacyOnlineStatus", PrivacyLevel.EVERYONE.name)
                    put("privacyProfilePhoto", PrivacyLevel.EVERYONE.name)
                    put("privacyGroupAdd", PrivacyLevel.EVERYONE.name)
                    put("privateNotifications", false)
                    put("blockedUserIds", emptyList<String>())
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }

                val publicMap = buildMap<String, Any> {
                    put("userId", uid)
                    put("username", username)
                    put("displayName", cleanName)
                    put("bio", cleanBio)
                    if (cleanPhoto != null) put("photoUrl", cleanPhoto)
                    put("online", true)
                    put("showOnlineStatus", true)
                    put("showLastSeen", true)
                    put("showProfilePhoto", true)
                    put("lastSeen", FieldValue.serverTimestamp())
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }

                val claimMap = buildMap<String, Any> {
                    put("userId", uid)
                    put("username", username)
                    put("displayName", cleanName)
                    if (cleanPhoto != null) put("photoUrl", cleanPhoto)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }

                tx.set(usernameRef, claimMap)
                tx.set(publicRef, publicMap)
                tx.set(userRef, accountMap)
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        username: String,
        displayName: String,
        bio: String,
        photoUrl: String?
    ): Result<Unit> {
        val cleanName = displayName.trim().take(60)
        val cleanBio = bio.trim().take(160)
        val cleanPhoto = photoUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(1000)

        var path = "users"
        return try {
            val uid = requireUserId()
            require(cleanName.isNotEmpty()) { "Display name required" }

            val userRef = db.collection("users").document(uid)
            val publicRef = db.collection("publicProfiles").document(uid)
            path = userRef.path

            val profileUpdate = buildMap<String, Any> {
                put("displayName", cleanName)
                put("bio", cleanBio)
                if (cleanPhoto != null) put("photoUrl", cleanPhoto)
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.update(userRef, profileUpdate)
            batch.update(publicRef, profileUpdate)
            if (username.isNotBlank()) {
                val claimRef = db.collection("usernames").document(username)
                val claimUpdate = buildMap<String, Any> {
                    put("displayName", cleanName)
                    if (cleanPhoto != null) put("photoUrl", cleanPhoto)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.update(claimRef, claimUpdate)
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

    suspend fun updatePresence(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val userRef = db.collection("users").document(uid)
        val publicRef = db.collection("publicProfiles").document(uid)
        return try {
            val payload = mapOf(
                "online" to online,
                "lastSeen" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.update(userRef, payload)
            batch.update(publicRef, payload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                Result.success(Unit)
            } else {
                handleFirestoreError(e, OperationType.UPDATE, userRef.path)
                Result.failure(e)
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun updatePrivacySettings(
        privacyLastSeen: PrivacyLevel,
        privacyOnlineStatus: PrivacyLevel,
        privacyProfilePhoto: PrivacyLevel,
        privacyGroupAdd: PrivacyLevel,
        privateNotifications: Boolean
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val publicRef = db.collection("publicProfiles").document(uid)
            path = userRef.path

            val batch = db.batch()
            batch.update(
                userRef,
                mapOf(
                    "privacyLastSeen" to privacyLastSeen.name,
                    "privacyOnlineStatus" to privacyOnlineStatus.name,
                    "privacyProfilePhoto" to privacyProfilePhoto.name,
                    "privacyGroupAdd" to privacyGroupAdd.name,
                    "privateNotifications" to privateNotifications,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                publicRef,
                mapOf(
                    "showOnlineStatus" to (privacyOnlineStatus != PrivacyLevel.NOBODY),
                    "showLastSeen" to (privacyLastSeen != PrivacyLevel.NOBODY),
                    "showProfilePhoto" to (privacyProfilePhoto != PrivacyLevel.NOBODY),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBlockUser(
        currentBlocked: List<String>,
        targetUid: String,
        block: Boolean
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            require(targetUid.isNotBlank() && targetUid != uid) { "Invalid target user ID" }
            val updated = if (block) {
                (currentBlocked + targetUid).distinct().take(100)
            } else {
                currentBlocked.filterNot { it == targetUid }
            }
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            userRef.update(
                mapOf(
                    "blockedUserIds" to updated,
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

    suspend fun searchUsersByUsername(prefix: String): Result<List<UsernameClaim>> {
        val path = "usernames"
        return try {
            val uid = requireUserId()
            val q = prefix.trim().lowercase().removePrefix("@")
            val snap = db.collection(path)
                .whereGreaterThanOrEqualTo("username", q)
                .whereLessThanOrEqualTo("username", q + "\uf8ff")
                .limit(20)
                .get()
                .await()
            val results = snap.toObjects(UsernameClaim::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.userId != uid }
            Result.success(results)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun addContact(claim: UsernameClaim): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            require(claim.userId.isNotBlank() && claim.userId != uid) { "Invalid contact" }
            val contactRef = db.collection("users").document(uid)
                .collection("contacts").document(claim.userId)
            path = contactRef.path
            val payload = buildMap<String, Any> {
                put("contactUid", claim.userId)
                put("username", claim.username)
                put("displayName", claim.displayName)
                claim.photoUrl?.takeIf { it.isNotBlank() }?.let { put("photoUrl", it) }
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            contactRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeContact(contactUid: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val contactRef = db.collection("users").document(uid)
                .collection("contacts").document(contactUid)
            path = contactRef.path
            contactRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountAndData(username: String): Result<Unit> {
        var path = "users"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Not authenticated")
            val uid = user.uid
            val userRef = db.collection("users").document(uid)
            val publicRef = db.collection("publicProfiles").document(uid)
            path = userRef.path

            val contactsSnap = userRef.collection("contacts").get().await()
            val batch = db.batch()
            contactsSnap.documents.forEach { batch.delete(it.reference) }
            if (username.isNotBlank()) {
                batch.delete(db.collection("usernames").document(username))
            }
            batch.delete(publicRef)
            batch.delete(userRef)
            batch.commit().await()

            user.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        val USERNAME_REGEX = Regex("^[a-z0-9_]{3,24}$")
    }
}
