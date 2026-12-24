package com.gru.app.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import com.gru.app.core.model.Bookmark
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
    val scroll: Float,
    val seconds: Long,
)

@Entity(
    tableName = "bookmark",
    primaryKeys = ["documentId", "page"],
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
)
internal data class BookmarkEntity(
    val documentId: String,
    val page: Int,
    val createdAt: Long,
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

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(progress: ReadingProgressEntity)

    @Query("UPDATE reading_progress SET page = :page, scroll = :scroll, openedAt = :openedAt WHERE documentId = :documentId")
    suspend fun move(
        documentId: String,
        page: Int,
        scroll: Float,
        openedAt: Long,
    )

    @Query("UPDATE reading_progress SET seconds = seconds + :seconds WHERE documentId = :documentId")
    suspend fun addTime(
        documentId: String,
        seconds: Long,
    )

    @Transaction
    suspend fun save(progress: ReadingProgressEntity) {
        insert(progress)
        move(progress.documentId, progress.page, progress.scroll, progress.openedAt)
    }

    @Query("SELECT * FROM bookmark WHERE documentId = :documentId ORDER BY page")
    fun bookmarks(documentId: String): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmark WHERE documentId = :documentId AND page = :page")
    suspend fun removeBookmark(
        documentId: String,
        page: Int,
    )
}

/** The library as it changes, for screens that follow it, and the student's place in each document. */
interface LibraryFeed {
    /** Every document that is not archived. */
    fun documents(): Flow<List<Document>>

    fun jobs(): Flow<List<ImportJob>>

    /** Most recently opened first. */
    fun progress(): Flow<List<ReadingProgress>>

    suspend fun progressOf(documentId: String): ReadingProgress?

    /** Keeps the place and when; the time read is only changed by [addTime]. */
    suspend fun save(progress: ReadingProgress)

    /** Adds to the time read of a document that already has a saved place. */
    suspend fun addTime(
        documentId: String,
        seconds: Long,
    )

    /** In page order. */
    fun bookmarks(documentId: String): Flow<List<Bookmark>>

    suspend fun setBookmark(
        bookmark: Bookmark,
        on: Boolean,
    )

    companion object {
        fun open(context: Context): LibraryFeed = RoomLibraryFeed(GruDatabase.shared(context).feed())
    }
}

private fun ReadingProgressEntity.toModel() = ReadingProgress(documentId, page, openedAt, scroll, seconds)

internal class RoomLibraryFeed(
    private val dao: LibraryFeedDao,
) : LibraryFeed {
    override fun documents() = dao.documents().map { all -> all.map { it.toModel() } }

    override fun jobs() = dao.jobs().map { all -> all.map { it.toModel() } }

    override fun progress() = dao.progress().map { all -> all.map { it.toModel() } }

    override suspend fun progressOf(documentId: String) = dao.progressOf(documentId)?.toModel()

    override suspend fun save(progress: ReadingProgress) =
        dao.save(with(progress) { ReadingProgressEntity(documentId, page, openedAt, scroll, seconds) })

    override suspend fun addTime(
        documentId: String,
        seconds: Long,
    ) = dao.addTime(documentId, seconds)

    override fun bookmarks(documentId: String) =
        dao.bookmarks(documentId).map { all -> all.map { Bookmark(it.documentId, it.page, it.createdAt) } }

    override suspend fun setBookmark(
        bookmark: Bookmark,
        on: Boolean,
    ) = if (on) {
        dao.add(BookmarkEntity(bookmark.documentId, bookmark.page, bookmark.createdAt))
    } else {
        dao.removeBookmark(bookmark.documentId, bookmark.page)
    }
}
