package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class StoryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    // Always pass R.string.firestore_database_id — never use parameterless getInstance() / Firebase.firestore.
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access cloud stories.")

    private fun storiesCollection(userId: String) =
        db.collection("users").document(userId).collection("stories")

    private fun messagesCollection(userId: String, storyId: String) =
        storiesCollection(userId).document(storyId).collection("messages")

    fun observeStories(userId: String): Flow<List<Story>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/stories"
        emitAll(
            storiesCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<Story> { it.pinned }
                                .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeStory(userId: String, storyId: String): Flow<Story?> = flow {
        if (userId.isBlank() || storyId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId/stories/$storyId"
        emitAll(
            storiesCollection(userId).document(storyId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(userId: String, storyId: String): Flow<List<ChatMessage>> = flow {
        if (userId.isBlank() || storyId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/stories/$storyId/messages"
        emitAll(
            messagesCollection(userId, storyId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<ChatMessage> { it.createdAt ?: Timestamp(0, 0) }
                                .thenBy { it.id }
                        )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createStory(draft: StoryDraft): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stories"
        return try {
            val uid = requireUserId()
            val title = draft.title.trim().take(MAX_TITLE_LEN)
            val charName = draft.characterName.trim().take(MAX_NAME_LEN)
            val userRole = draft.userRole.trim().ifBlank { "Classmate" }.take(MAX_NAME_LEN)
            val setting = draft.setting.trim().take(MAX_LONG_LEN)
            val instructions = draft.aiInstructions.trim().take(MAX_LONG_LEN)
            val opening = draft.openingMessage.trim().take(MAX_MESSAGE_LEN)

            require(title.isNotEmpty()) { "Story title is required." }
            require(charName.isNotEmpty()) { "Character name is required." }

            val storyRef = storiesCollection(uid).document()
            docPath = storyRef.path
            val preview = opening.take(MAX_PREVIEW_LEN)
            val initialCount = if (opening.isNotEmpty()) 1L else 0L

            val batch = db.batch()
            val storyPayload = mapOf(
                "userId" to uid,
                "title" to title,
                "genre" to draft.genre.name,
                "coverKey" to draft.coverKey.name,
                "characterName" to charName,
                "userRole" to userRole,
                "setting" to setting,
                "aiInstructions" to instructions,
                "language" to draft.language.name,
                "mood" to draft.mood.name,
                "lastMessagePreview" to preview,
                "messageCount" to initialCount,
                "pinned" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            batch.set(storyRef, storyPayload)

            if (opening.isNotEmpty()) {
                val msgRef = messagesCollection(uid, storyRef.id).document()
                val msgPayload = mapOf(
                    "userId" to uid,
                    "storyId" to storyRef.id,
                    "sender" to MessageSender.AI.name,
                    "text" to opening,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                batch.set(msgRef, msgPayload)
            }

            batch.commit().await()
            Result.success(storyRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createFromTemplate(template: StoryTemplate): Result<String> =
        createStory(
            StoryDraft(
                title = template.title,
                genre = template.genre,
                coverKey = template.coverKey,
                characterName = template.characterName,
                userRole = template.userRole,
                setting = template.setting,
                aiInstructions = template.aiInstructions,
                language = template.language,
                mood = template.mood,
                openingMessage = template.openingMessage,
            )
        )

    suspend fun updateStory(storyId: String, draft: StoryDraft, pinned: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stories/$storyId"
        return try {
            val uid = requireUserId()
            require(storyId.isNotBlank()) { "Story ID must not be blank." }
            val title = draft.title.trim().take(MAX_TITLE_LEN)
            val charName = draft.characterName.trim().take(MAX_NAME_LEN)
            val userRole = draft.userRole.trim().ifBlank { "Classmate" }.take(MAX_NAME_LEN)
            require(title.isNotEmpty()) { "Story title is required." }
            require(charName.isNotEmpty()) { "Character name is required." }

            val docRef = storiesCollection(uid).document(storyId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to title,
                    "genre" to draft.genre.name,
                    "coverKey" to draft.coverKey.name,
                    "characterName" to charName,
                    "userRole" to userRole,
                    "setting" to draft.setting.trim().take(MAX_LONG_LEN),
                    "aiInstructions" to draft.aiInstructions.trim().take(MAX_LONG_LEN),
                    "language" to draft.language.name,
                    "mood" to draft.mood.name,
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePin(storyId: String, pinned: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stories/$storyId"
        return try {
            val uid = requireUserId()
            require(storyId.isNotBlank()) { "Story ID must not be blank." }
            val docRef = storiesCollection(uid).document(storyId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addMessage(
        storyId: String,
        sender: MessageSender,
        text: String,
        newCount: Long,
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stories/$storyId/messages"
        return try {
            val uid = requireUserId()
            require(storyId.isNotBlank()) { "Story ID must not be blank." }
            val cleanText = text.trim().take(MAX_MESSAGE_LEN)
            require(cleanText.isNotEmpty()) { "Message text cannot be empty." }

            val storyRef = storiesCollection(uid).document(storyId)
            val msgRef = messagesCollection(uid, storyId).document()
            docPath = msgRef.path

            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "userId" to uid,
                    "storyId" to storyId,
                    "sender" to sender.name,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                storyRef,
                mapOf(
                    "lastMessagePreview" to cleanText.take(MAX_PREVIEW_LEN),
                    "messageCount" to newCount.coerceIn(0L, 100_000L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMessageText(storyId: String, messageId: String, text: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stories/$storyId/messages/$messageId"
        return try {
            val uid = requireUserId()
            require(storyId.isNotBlank() && messageId.isNotBlank()) { "Story/message ID cannot be blank." }
            val cleanText = text.trim().take(MAX_MESSAGE_LEN)
            require(cleanText.isNotEmpty()) { "Message cannot be empty." }

            val msgRef = messagesCollection(uid, storyId).document(messageId)
            docPath = msgRef.path
            msgRef.update(mapOf("text" to cleanText)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stories/$storyId"
        return try {
            val uid = requireUserId()
            require(storyId.isNotBlank()) { "Story ID must not be blank." }
            val storyRef = storiesCollection(uid).document(storyId)
            docPath = storyRef.path

            val messages = messagesCollection(uid, storyId).get().await()
            messages.documents.chunked(MAX_BATCH_OPS).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            storyRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearMessages(storyId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stories/$storyId/messages"
        return try {
            val uid = requireUserId()
            require(storyId.isNotBlank()) { "Story ID must not be blank." }
            val storyRef = storiesCollection(uid).document(storyId)
            val messages = messagesCollection(uid, storyId).get().await()

            messages.documents.chunked(MAX_BATCH_OPS).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            storyRef.update(
                mapOf(
                    "lastMessagePreview" to "",
                    "messageCount" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * One-time automatic migration: if this device still holds older chats in local Room
     * (`kathaverse_local.db`), back them up to Firestore under the signed-in user once.
     */
    suspend fun migrateLocalRoomChatsOnce(context: Context): Int = withContext(Dispatchers.IO) {
        val uid = auth.currentUser?.uid ?: return@withContext 0
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(MIGRATION_PREFS, Context.MODE_PRIVATE)
        val flagKey = "migrated_$uid"
        if (prefs.getBoolean(flagKey, false)) return@withContext 0

        try {
            val localDb = KathaVerseDatabase.getInstance(appCtx)
            val dao = localDb.storyDao()
            val localStories = dao.getAllStoriesOnce()
            if (localStories.isEmpty()) {
                prefs.edit().putBoolean(flagKey, true).apply()
                return@withContext 0
            }

            var migratedCount = 0
            localStories.forEach { storyEntity ->
                val safeId = sanitizeFirestoreId(storyEntity.id)
                val storyRef = storiesCollection(uid).document(safeId)
                val existing = storyRef.get().await()
                if (existing.exists()) return@forEach

                val msgs = dao.getMessagesOnce(storyEntity.id)
                val validGenre = enumValues<StoryGenre>().firstOrNull { it.name == storyEntity.genre }?.name
                    ?: StoryGenre.CUSTOM.name
                val validCover = enumValues<CoverKey>().firstOrNull { it.name == storyEntity.coverKey }?.name
                    ?: CoverKey.GRAD_ROSE.name
                val validLang = enumValues<ReplyLanguage>().firstOrNull { it.name == storyEntity.language }?.name
                    ?: ReplyLanguage.HINGLISH.name
                val validMood = enumValues<StoryMood>().firstOrNull { it.name == storyEntity.mood }?.name
                    ?: StoryMood.ROMANTIC.name

                storyRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to storyEntity.title.trim().ifBlank { "Saved Story" }.take(MAX_TITLE_LEN),
                        "genre" to validGenre,
                        "coverKey" to validCover,
                        "characterName" to storyEntity.characterName.trim().ifBlank { "Character" }.take(MAX_NAME_LEN),
                        "userRole" to storyEntity.userRole.trim().ifBlank { "Classmate" }.take(MAX_NAME_LEN),
                        "setting" to storyEntity.setting.trim().take(MAX_LONG_LEN),
                        "aiInstructions" to storyEntity.aiInstructions.trim().take(MAX_LONG_LEN),
                        "language" to validLang,
                        "mood" to validMood,
                        "lastMessagePreview" to storyEntity.lastMessagePreview.trim().take(MAX_PREVIEW_LEN),
                        "messageCount" to msgs.size.toLong().coerceIn(0L, 100_000L),
                        "pinned" to storyEntity.pinned,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()

                msgs.chunked(MAX_BATCH_OPS).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { m ->
                        val msgText = m.text.trim().take(MAX_MESSAGE_LEN)
                        if (msgText.isEmpty()) return@forEach
                        val safeSender = enumValues<MessageSender>().firstOrNull { it.name == m.sender }?.name
                            ?: MessageSender.USER.name
                        val msgRef = messagesCollection(uid, safeId).document(sanitizeFirestoreId(m.id))
                        batch.set(
                            msgRef,
                            mapOf(
                                "userId" to uid,
                                "storyId" to safeId,
                                "sender" to safeSender,
                                "text" to msgText,
                                "createdAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                    }
                    batch.commit().await()
                }
                migratedCount++
            }
            prefs.edit().putBoolean(flagKey, true).apply()
            Log.d(TAG, "Migrated $migratedCount local Room stories to Firestore.")
            migratedCount
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Local Room -> Firestore migration skipped: ${e.message}")
            0
        }
    }

    private fun sanitizeFirestoreId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "item_${System.currentTimeMillis()}" }.take(120)

    companion object {
        private const val TAG = "StoryRepository"
        private const val MIGRATION_PREFS = "kathaverse_cloud_migration"
        private const val MAX_BATCH_OPS = 400
        const val MAX_TITLE_LEN = 80
        const val MAX_NAME_LEN = 50
        const val MAX_LONG_LEN = 1200
        const val MAX_PREVIEW_LEN = 200
        const val MAX_MESSAGE_LEN = 4000
    }
}
