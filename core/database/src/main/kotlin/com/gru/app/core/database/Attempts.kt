package com.gru.app.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Query
import androidx.room.Upsert
import com.gru.app.core.model.StudentAttempt

private const val BETWEEN_HINTS = "\u001e"

@Entity(
    tableName = "student_attempt",
    primaryKeys = ["documentId", "problem"],
    indices = [Index("documentId")],
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
)
internal data class AttemptEntity(
    val documentId: String,
    val problem: String,
    val level: Int,
    val failed: Int,
    val hints: String,
    val finished: Boolean,
    val updatedAt: Long,
)

@Dao
internal interface AttemptDao {
    @Query("SELECT * FROM student_attempt WHERE documentId = :documentId AND problem = :problem")
    suspend fun find(
        documentId: String,
        problem: String,
    ): AttemptEntity?

    @Query("SELECT * FROM student_attempt WHERE documentId = :documentId ORDER BY updatedAt DESC LIMIT 1")
    suspend fun latest(documentId: String): AttemptEntity?

    @Query("SELECT * FROM student_attempt ORDER BY updatedAt")
    suspend fun all(): List<AttemptEntity>

    @Upsert
    suspend fun save(attempt: AttemptEntity)
}

/** Problems the student is working through. Removing a document removes them. */
interface AttemptStore {
    suspend fun find(
        documentId: String,
        problem: String,
    ): StudentAttempt?

    /** The problem of this file worked on last. */
    suspend fun latest(documentId: String): StudentAttempt?

    suspend fun save(attempt: StudentAttempt)

    /** Every problem of every file, oldest first. */
    suspend fun all(): List<StudentAttempt>

    companion object {
        fun open(context: Context): AttemptStore = RoomAttemptStore(GruDatabase.shared(context).attempts())
    }
}

internal class RoomAttemptStore(
    private val dao: AttemptDao,
) : AttemptStore {
    override suspend fun find(
        documentId: String,
        problem: String,
    ) = dao.find(documentId, problem)?.toModel()

    override suspend fun latest(documentId: String) = dao.latest(documentId)?.toModel()

    override suspend fun all() = dao.all().map { it.toModel() }

    override suspend fun save(attempt: StudentAttempt) =
        with(attempt) {
            dao.save(AttemptEntity(documentId, problem, level, failed, hints.joinToString(BETWEEN_HINTS), finished, updatedAt))
        }
}

private fun AttemptEntity.toModel() =
    StudentAttempt(documentId, problem, level, failed, hints.split(BETWEEN_HINTS).filter(String::isNotEmpty), finished, updatedAt)
