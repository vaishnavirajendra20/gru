package com.gru.app.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.gru.app.core.model.Document
import com.gru.app.core.model.ImportJob
import com.gru.app.core.model.ReadingProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(
    tableName = "reading_progress",
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
)
internal data class ReadingProgressEntity(
    @PrimaryKey val documentId: String,
    val page: Int,
    val openedAt: Long,
)

@Dao
internal interface LibraryFeedDao {
    @Query(
        "SELECT * FROM document WHERE id NOT IN (SELECT documentId FROM filing WHERE archived) ORDER BY createdAt DESC",
    )
    fun documents(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM index_job")
    fun jobs(): Flow<List<IndexJobEntity>>

    @Query("SELECT * FROM reading_progress ORDER BY openedAt DESC")
    fun progress(): Flow<List<ReadingProgressEntity>>

    @Query("SELECT * FROM reading_progress WHERE documentId = :documentId")
    suspend fun progressOf(documentId: String): ReadingProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(progress: ReadingProgressEntity)
}

/** The library as it changes, for screens that follow it, and the student's place in each document. */
interface LibraryFeed {
    /** Every document that is not archived. */
    fun documents(): Flow<List<Document>>

    fun jobs(): Flow<List<ImportJob>>

    /** Most recently opened first. */
    fun progress(): Flow<List<ReadingProgress>>

    suspend fun progressOf(documentId: String): ReadingProgress?

    suspend fun save(progress: ReadingProgress)

    companion object {
        fun open(context: Context): LibraryFeed = RoomLibraryFeed(GruDatabase.shared(context).feed())
    }
}

private fun ReadingProgressEntity.toModel() = ReadingProgress(documentId, page, openedAt)

internal class RoomLibraryFeed(
    private val dao: LibraryFeedDao,
) : LibraryFeed {
    override fun documents() = dao.documents().map { all -> all.map { it.toModel() } }

    override fun jobs() = dao.jobs().map { all -> all.map { it.toModel() } }

    override fun progress() = dao.progress().map { all -> all.map { it.toModel() } }

    override suspend fun progressOf(documentId: String) = dao.progressOf(documentId)?.toModel()

    override suspend fun save(progress: ReadingProgress) =
        dao.save(ReadingProgressEntity(progress.documentId, progress.page, progress.openedAt))
}
