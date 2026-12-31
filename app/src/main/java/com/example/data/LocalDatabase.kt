package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import java.util.Date

@Entity(tableName = "stories")
data class StoryEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val genre: String,
    val coverKey: String,
    val characterName: String,
    val userRole: String,
    val setting: String,
    val aiInstructions: String,
    val language: String,
    val mood: String,
    val lastMessagePreview: String,
    val messageCount: Long,
    val pinned: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long,
) {
    fun toModel(): Story = Story(
        id = id,
        userId = userId,
        title = title,
        genre = genre,
        coverKey = coverKey,
        characterName = characterName,
        userRole = userRole,
        setting = setting,
        aiInstructions = aiInstructions,
        language = language,
        mood = mood,
        lastMessagePreview = lastMessagePreview,
        messageCount = messageCount,
        pinned = pinned,
        createdAt = Timestamp(Date(createdAtMs)),
        updatedAt = Timestamp(Date(updatedAtMs)),
    )
}

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = StoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["storyId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index(value = ["storyId"])],
)
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val storyId: String,
    val sender: String,
    val text: String,
    val createdAtMs: Long,
) {
    fun toModel(): ChatMessage = ChatMessage(
        id = id,
        userId = userId,
        storyId = storyId,
        sender = sender,
        text = text,
        createdAt = Timestamp(Date(createdAtMs)),
    )
}

@Dao
interface StoryDao {
    @Query("SELECT * FROM stories WHERE userId = :userId ORDER BY pinned DESC, updatedAtMs DESC")
    fun observeStories(userId: String): Flow<List<StoryEntity>>

    @Query("SELECT * FROM stories WHERE id = :storyId LIMIT 1")
    fun observeStory(storyId: String): Flow<StoryEntity?>

    @Query("SELECT * FROM chat_messages WHERE storyId = :storyId ORDER BY createdAtMs ASC, id ASC")
    fun observeMessages(storyId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM stories WHERE id = :storyId)")
    suspend fun storyExists(storyId: String): Boolean

    @Query("SELECT * FROM stories ORDER BY createdAtMs ASC")
    suspend fun getAllStoriesOnce(): List<StoryEntity>

    @Query("SELECT * FROM chat_messages WHERE storyId = :storyId ORDER BY createdAtMs ASC, id ASC")
    suspend fun getMessagesOnce(storyId: String): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStory(story: StoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity)

    @Query(
        """
        UPDATE stories SET
            title = :title,
            genre = :genre,
            coverKey = :coverKey,
            characterName = :characterName,
            userRole = :userRole,
            setting = :setting,
            aiInstructions = :aiInstructions,
            language = :language,
            mood = :mood,
            pinned = :pinned,
            updatedAtMs = :updatedAtMs
        WHERE id = :storyId
        """
    )
    suspend fun updateStoryFields(
        storyId: String,
        title: String,
        genre: String,
        coverKey: String,
        characterName: String,
        userRole: String,
        setting: String,
        aiInstructions: String,
        language: String,
        mood: String,
        pinned: Boolean,
        updatedAtMs: Long,
    )

    @Query("UPDATE stories SET pinned = :pinned, updatedAtMs = :updatedAtMs WHERE id = :storyId")
    suspend fun updatePin(storyId: String, pinned: Boolean, updatedAtMs: Long)

    @Query(
        "UPDATE stories SET lastMessagePreview = :preview, messageCount = :count, updatedAtMs = :updatedAtMs WHERE id = :storyId"
    )
    suspend fun updatePreview(storyId: String, preview: String, count: Long, updatedAtMs: Long)

    @Query("UPDATE chat_messages SET text = :text WHERE id = :messageId AND storyId = :storyId")
    suspend fun updateMessageText(storyId: String, messageId: String, text: String)

    @Query("DELETE FROM chat_messages WHERE storyId = :storyId")
    suspend fun deleteMessagesForStory(storyId: String)

    @Query("DELETE FROM stories WHERE id = :storyId")
    suspend fun deleteStoryById(storyId: String)
}

@Database(
    entities = [StoryEntity::class, ChatMessageEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class KathaVerseDatabase : RoomDatabase() {
    abstract fun storyDao(): StoryDao

    companion object {
        @Volatile
        private var INSTANCE: KathaVerseDatabase? = null

        fun getInstance(context: Context): KathaVerseDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KathaVerseDatabase::class.java,
                    "kathaverse_local.db",
                ).build().also { INSTANCE = it }
            }
    }
}
