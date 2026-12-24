package com.example.data

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

class StoryRepository(
    private val database: KathaVerseDatabase,
) {
    private val dao: StoryDao = database.storyDao()

    constructor(context: Context) : this(
        KathaVerseDatabase.getInstance(context.applicationContext)
    )

    fun observeStories(userId: String = LOCAL_USER_ID): Flow<List<Story>> =
        dao.observeStories(userId).map { list -> list.map { it.toModel() } }

    fun observeStory(userId: String = LOCAL_USER_ID, storyId: String): Flow<Story?> =
        dao.observeStory(storyId).map { it?.toModel() }

    fun observeMessages(userId: String = LOCAL_USER_ID, storyId: String): Flow<List<ChatMessage>> =
        dao.observeMessages(storyId).map { list -> list.map { it.toModel() } }

    suspend fun createStory(draft: StoryDraft): Result<String> = withContext(Dispatchers.IO) {
        try {
            val title = draft.title.trim().take(MAX_TITLE_LEN)
            val charName = draft.characterName.trim().take(MAX_NAME_LEN)
            val userRole = draft.userRole.trim().ifBlank { "Classmate" }.take(MAX_NAME_LEN)
            val setting = draft.setting.trim().take(MAX_LONG_LEN)
            val instructions = draft.aiInstructions.trim().take(MAX_LONG_LEN)
            val opening = draft.openingMessage.trim().take(MAX_MESSAGE_LEN)

            require(title.isNotEmpty()) { "Story title is required." }
            require(charName.isNotEmpty()) { "Character name is required." }

            val now = System.currentTimeMillis()
            val storyId = UUID.randomUUID().toString()
            val preview = opening.take(MAX_PREVIEW_LEN)
            val initialCount = if (opening.isNotEmpty()) 1L else 0L

            database.withTransaction {
                dao.insertStory(
                    StoryEntity(
                        id = storyId,
                        userId = LOCAL_USER_ID,
                        title = title,
                        genre = draft.genre.name,
                        coverKey = draft.coverKey.name,
                        characterName = charName,
                        userRole = userRole,
                        setting = setting,
                        aiInstructions = instructions,
                        language = draft.language.name,
                        mood = draft.mood.name,
                        lastMessagePreview = preview,
                        messageCount = initialCount,
                        pinned = false,
                        createdAtMs = now,
                        updatedAtMs = now,
                    )
                )

                if (opening.isNotEmpty()) {
                    dao.insertMessage(
                        ChatMessageEntity(
                            id = UUID.randomUUID().toString(),
                            userId = LOCAL_USER_ID,
                            storyId = storyId,
                            sender = MessageSender.AI.name,
                            text = opening,
                            createdAtMs = now,
                        )
                    )
                }
            }
            Result.success(storyId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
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

    suspend fun updateStory(storyId: String, draft: StoryDraft, pinned: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                require(storyId.isNotBlank()) { "Story ID must not be blank." }
                val title = draft.title.trim().take(MAX_TITLE_LEN)
                val charName = draft.characterName.trim().take(MAX_NAME_LEN)
                val userRole = draft.userRole.trim().ifBlank { "Classmate" }.take(MAX_NAME_LEN)
                require(title.isNotEmpty()) { "Story title is required." }
                require(charName.isNotEmpty()) { "Character name is required." }

                dao.updateStoryFields(
                    storyId = storyId,
                    title = title,
                    genre = draft.genre.name,
                    coverKey = draft.coverKey.name,
                    characterName = charName,
                    userRole = userRole,
                    setting = draft.setting.trim().take(MAX_LONG_LEN),
                    aiInstructions = draft.aiInstructions.trim().take(MAX_LONG_LEN),
                    language = draft.language.name,
                    mood = draft.mood.name,
                    pinned = pinned,
                    updatedAtMs = System.currentTimeMillis(),
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun togglePin(storyId: String, pinned: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                dao.updatePin(storyId, pinned, System.currentTimeMillis())
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun addMessage(
        storyId: String,
        sender: MessageSender,
        text: String,
        newCount: Long,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanText = text.trim().take(MAX_MESSAGE_LEN)
            require(cleanText.isNotEmpty()) { "Message text cannot be empty." }
            val now = System.currentTimeMillis()
            val messageId = UUID.randomUUID().toString()

            val saved = database.withTransaction {
                if (!dao.storyExists(storyId)) return@withTransaction false
                dao.insertMessage(
                    ChatMessageEntity(
                        id = messageId,
                        userId = LOCAL_USER_ID,
                        storyId = storyId,
                        sender = sender.name,
                        text = cleanText,
                        createdAtMs = now,
                    )
                )
                dao.updatePreview(
                    storyId = storyId,
                    preview = cleanText.take(MAX_PREVIEW_LEN),
                    count = newCount.coerceIn(0L, 100_000L),
                    updatedAtMs = now,
                )
                true
            }
            if (!saved) {
                return@withContext Result.failure(IllegalStateException("Story is no longer available."))
            }
            Result.success(messageId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateMessageText(storyId: String, messageId: String, text: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val cleanText = text.trim().take(MAX_MESSAGE_LEN)
                require(cleanText.isNotEmpty()) { "Message cannot be empty." }
                dao.updateMessageText(storyId, messageId, cleanText)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun deleteStory(storyId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            database.withTransaction {
                dao.deleteMessagesForStory(storyId)
                dao.deleteStoryById(storyId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearMessages(storyId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            database.withTransaction {
                dao.deleteMessagesForStory(storyId)
                dao.updatePreview(
                    storyId = storyId,
                    preview = "",
                    count = 0L,
                    updatedAtMs = System.currentTimeMillis(),
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        const val LOCAL_USER_ID = "local_user"
        const val MAX_TITLE_LEN = 80
        const val MAX_NAME_LEN = 50
        const val MAX_LONG_LEN = 1200
        const val MAX_PREVIEW_LEN = 200
        const val MAX_MESSAGE_LEN = 4000
    }
}
