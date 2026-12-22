package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SunuRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync your SUNU data.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun handleFlowError(error: Throwable, uid: String, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    // --- Profile ---

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    suspend fun ensureProfileExists(defaultDisplayName: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = defaultDisplayName.trim().ifBlank { "Friend" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "preferredLanguage" to "en",
                    "wakeWord" to "Hello Maya",
                    "companionMode" to true,
                    "selectedOutfit" to "obsidian_jacket",
                    "selectedBackground" to "cyber_sakura",
                    "selectedTheme" to "obsidian_violet",
                    "onboardingCompleted" to false,
                    "voiceSpeed" to 1.0,
                    "voicePitch" to 1.05,
                    "voiceName" to "default",
                    "aiProvider" to "firebase_ai",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(fields: Map<String, Any>): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val allowed = setOf(
                "displayName", "preferredLanguage", "wakeWord", "companionMode",
                "selectedOutfit", "selectedBackground", "selectedTheme",
                "onboardingCompleted", "voiceSpeed", "voicePitch", "voiceName", "aiProvider"
            )
            val sanitized = fields.filterKeys { it in allowed }.toMutableMap()
            sanitized["updatedAt"] = FieldValue.serverTimestamp()
            ref.update(sanitized).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Conversations & Messages ---

    fun observeConversations(uid: String): Flow<List<Conversation>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/conversations"
        emitAll(
            userDoc(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeMessages(uid: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        require(uid.isNotBlank() && conversationId.isNotBlank())
        val path = "users/$uid/conversations/$conversationId/messages"
        emitAll(
            userDoc(uid).collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createConversation(title: String, mode: String, preview: String = ""): Result<String> {
        var path = "users/conversations"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("conversations").document()
            path = ref.path
            val safeTitle = title.trim().ifBlank { "New Chat" }.take(120)
            val safeMode = ChatMode.fromId(mode).id
            val safePreview = preview.trim().take(300)
            val payload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "mode" to safeMode,
                "preview" to safePreview,
                "messageCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addMessage(
        conversationId: String,
        role: String,
        text: String,
        attachmentType: String = "none",
        attachmentLabel: String? = null,
        sourceLinks: List<String> = emptyList(),
        updateTitle: String? = null
    ): Result<String> {
        var path = "users/conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            val safeText = text.trim().ifBlank { "..." }.take(19500)
            val safeRole = if (role == "model") "model" else "user"
            val safeAttach = if (attachmentType in setOf("none", "image", "pdf", "search")) attachmentType else "none"
            val convRef = userDoc(uid).collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()
            path = msgRef.path

            val raw = mutableMapOf<String, Any?>(
                "userId" to uid,
                "role" to safeRole,
                "text" to safeText,
                "attachmentType" to safeAttach,
                "attachmentLabel" to attachmentLabel?.trim()?.take(200)?.takeIf { it.isNotEmpty() },
                "sourceLinks" to sourceLinks.take(10).map { it.take(500) }.takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val payload = raw.filterValues { it != null }
            msgRef.set(payload).await()

            val convUpdate = mutableMapOf<String, Any>(
                "preview" to safeText.take(280),
                "messageCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!updateTitle.isNullOrBlank()) {
                convUpdate["title"] = updateTitle.trim().take(120)
            }
            convRef.update(convUpdate).await()
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMessageText(conversationId: String, messageId: String, newText: String): Result<Unit> {
        var path = "users/conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val safeText = newText.trim().take(19500)
            require(safeText.isNotEmpty()) { "Message text cannot be empty" }
            val ref = userDoc(uid).collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
            path = ref.path
            ref.update(
                mapOf(
                    "text" to safeText,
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

    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> {
        var path = "users/conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        var path = "users/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val convRef = userDoc(uid).collection("conversations").document(conversationId)
            path = convRef.path
            val messages = convRef.collection("messages").get().await()
            val batch = db.batch()
            messages.documents.forEach { batch.delete(it.reference) }
            batch.delete(convRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllConversations(): Result<Unit> {
        var path = "users/conversations"
        return try {
            val uid = requireUserId()
            val convs = userDoc(uid).collection("conversations").get().await()
            path = "users/$uid/conversations"
            for (conv in convs.documents) {
                val msgs = conv.reference.collection("messages").get().await()
                val batch = db.batch()
                msgs.documents.forEach { batch.delete(it.reference) }
                batch.delete(conv.reference)
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Personal Memories ---

    fun observeMemories(uid: String): Flow<List<PersonalMemory>> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/memories"
        emitAll(
            userDoc(uid).collection("memories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PersonalMemory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveMemory(category: String, key: String, value: String, existingId: String? = null): Result<Unit> {
        var path = "users/memories"
        return try {
            val uid = requireUserId()
            val safeCat = if (category in setOf("name", "language", "preference", "topic", "setting", "other")) category else "other"
            val safeKey = key.trim().take(80)
            val safeVal = value.trim().take(500)
            require(safeKey.isNotEmpty() && safeVal.isNotEmpty()) { "Memory key and value are required." }

            val ref = if (existingId.isNullOrBlank()) {
                userDoc(uid).collection("memories").document()
            } else {
                userDoc(uid).collection("memories").document(existingId)
            }
            path = ref.path
            if (existingId.isNullOrBlank()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "category" to safeCat,
                        "memoryKey" to safeKey,
                        "memoryValue" to safeVal,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "category" to safeCat,
                        "memoryKey" to safeKey,
                        "memoryValue" to safeVal,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        var path = "users/memories/$memoryId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("memories").document(memoryId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Saved Music Tracks ---

    fun observeTracks(uid: String): Flow<List<SavedTrack>> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/music_tracks"
        emitAll(
            userDoc(uid).collection("music_tracks")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedTrack::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveTrack(title: String, style: String, lyrics: String, audioUrl: String? = null): Result<Unit> {
        var path = "users/music_tracks"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("music_tracks").document()
            path = ref.path
            val status = if (!audioUrl.isNullOrBlank()) "audio_ready" else "lyrics_ready"
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "Untitled Track" }.take(120),
                "style" to style.trim().ifBlank { "Anime Pop" }.take(80),
                "lyrics" to lyrics.trim().take(11900),
                "audioUrl" to audioUrl?.trim()?.take(1000)?.takeIf { it.isNotEmpty() },
                "status" to status,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTrack(trackId: String): Result<Unit> {
        var path = "users/music_tracks/$trackId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("music_tracks").document(trackId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Studio Image Gallery Metadata ---

    fun observeStudioImages(uid: String): Flow<List<StudioImageMeta>> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/studio_prompts"
        emitAll(
            userDoc(uid).collection("studio_prompts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudioImageMeta::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveStudioImageMeta(prompt: String, style: String, aspectRatio: String, localPath: String?): Result<Unit> {
        var path = "users/studio_prompts"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("studio_prompts").document()
            path = ref.path
            val safeStyle = if (style in setOf("anime", "gaming_pfp", "logo", "wallpaper", "edit")) style else "anime"
            val safeRatio = if (aspectRatio in setOf("1:1", "3:4", "4:3", "9:16", "16:9")) aspectRatio else "1:1"
            val payload = mapOf(
                "userId" to uid,
                "prompt" to prompt.trim().take(1000),
                "style" to safeStyle,
                "aspectRatio" to safeRatio,
                "localPath" to localPath?.take(500)?.takeIf { it.isNotBlank() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudioImageMeta(itemId: String): Result<Unit> {
        var path = "users/studio_prompts/$itemId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("studio_prompts").document(itemId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
