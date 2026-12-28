package com.gru.app.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction

@Entity(tableName = "conversation", indices = [Index("documentId")])
internal data class ConversationEntity(
    @PrimaryKey val id: String,
    val documentId: String?,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "conversation_message",
    foreignKeys = [ForeignKey(ConversationEntity::class, ["id"], ["conversationId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("conversationId", "position", unique = true)],
)
internal data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String,
    val text: String,
    /** JSON list of citations; filled from Part 2.14. */
    val citations: String?,
    val position: Int,
    val createdAt: Long,
    val updatedAt: Long,
    /** Null for the local model; see StoredMessage.source. */
    val source: String? = null,
)

@Entity(
    tableName = "session_summary",
    foreignKeys = [ForeignKey(ConversationEntity::class, ["id"], ["conversationId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("conversationId", unique = true)],
)
internal data class SummaryEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val text: String,
    val coveredUpTo: Int,
    val byModel: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

@Dao
internal interface ConversationDao {
    @Insert
    suspend fun insert(conversation: ConversationEntity)

    @Query("SELECT * FROM conversation ORDER BY updatedAt DESC, createdAt DESC")
    suspend fun conversations(): List<ConversationEntity>

    @Query("SELECT * FROM conversation_message WHERE conversationId = :id ORDER BY position")
    suspend fun messages(id: String): List<MessageEntity>

    @Query("SELECT COALESCE(MAX(position), 0) FROM conversation_message WHERE conversationId = :id")
    suspend fun lastPosition(id: String): Int

    @Insert
    suspend fun insert(message: MessageEntity)

    @Query("UPDATE conversation SET updatedAt = :now WHERE id = :id")
    suspend fun touch(
        id: String,
        now: Long,
    )

    /** Position and insert in one transaction, so two writers cannot take the same place. */
    @Transaction
    suspend fun append(message: MessageEntity) {
        insert(message.copy(position = lastPosition(message.conversationId) + 1))
        touch(message.conversationId, message.createdAt)
    }

    @Query("DELETE FROM conversation_message WHERE id = :messageId")
    suspend fun deleteMessage(messageId: String)

    @Query("SELECT * FROM session_summary WHERE conversationId = :id")
    suspend fun summary(id: String): SummaryEntity?

    /** One summary per conversation: the unique index makes a new one replace the old. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(summary: SummaryEntity)

    @Query("DELETE FROM conversation WHERE id = :id")
    suspend fun delete(id: String)
}
