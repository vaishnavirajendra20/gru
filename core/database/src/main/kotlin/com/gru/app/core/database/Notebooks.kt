package com.gru.app.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import com.gru.app.core.model.NoteHit
import com.gru.app.core.model.NotePage
import com.gru.app.core.model.Notebook
import com.gru.app.core.model.PageTemplate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val MOST_HITS = 100

@Entity(tableName = "notebook")
internal data class NotebookEntity(
    @PrimaryKey val id: String,
    val name: String,
    val folderId: String?,
)

@Entity(
    tableName = "note_page",
    indices = [Index("notebookId")],
    foreignKeys = [ForeignKey(NotebookEntity::class, ["id"], ["notebookId"], onDelete = ForeignKey.CASCADE)],
)
internal data class NotePageEntity(
    @PrimaryKey val id: String,
    val notebookId: String,
    val position: Int,
    val title: String,
    val template: String,
)

internal data class NoteHitRow(
    val notebookId: String,
    val notebookName: String,
    val pageId: String,
    val pageTitle: String,
    val position: Int,
    val words: String,
)

@Dao
internal interface NotebookDao {
    @Query("SELECT * FROM notebook ORDER BY name COLLATE NOCASE, id")
    fun notebooks(): Flow<List<NotebookEntity>>

    @Query("SELECT * FROM note_page WHERE notebookId = :notebookId ORDER BY position, id")
    fun pages(notebookId: String): Flow<List<NotePageEntity>>

    @Upsert
    suspend fun save(notebook: NotebookEntity)

    @Upsert
    suspend fun save(page: NotePageEntity)

    @Query("DELETE FROM notebook WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM note_page WHERE id = :id")
    suspend fun deletePage(id: String)

    @Query(
        "SELECT n.id AS notebookId, n.name AS notebookName, p.id AS pageId, p.title AS pageTitle, p.position AS position, " +
            "COALESCE(b.text, '') AS words FROM note_page p JOIN notebook n ON n.id = p.notebookId LEFT JOIN note_block b " +
            "ON b.pageId = p.id AND b.text LIKE :like ESCAPE '\\' WHERE b.id IS NOT NULL OR p.title LIKE :like ESCAPE '\\' " +
            "ORDER BY n.name COLLATE NOCASE, p.position, b.position LIMIT :limit",
    )
    suspend fun search(
        like: String,
        limit: Int,
    ): List<NoteHitRow>
}

/** Notebooks and their pages (Part 4.6); what is on a page is in [NoteBlockStore]. */
interface NotebookStore {
    /** By name. */
    fun notebooks(): Flow<List<Notebook>>

    fun pages(notebookId: String): Flow<List<NotePage>>

    suspend fun save(notebook: Notebook)

    suspend fun save(page: NotePage)

    /** Removes the notebook with its pages. */
    suspend fun delete(notebookId: String)

    suspend fun deletePage(pageId: String)

    /** Pages whose title or text holds [words]. */
    suspend fun search(words: String): List<NoteHit>

    companion object {
        fun open(context: Context): NotebookStore = RoomNotebookStore(GruDatabase.shared(context).notebooks())
    }
}

internal class RoomNotebookStore(
    private val dao: NotebookDao,
) : NotebookStore {
    override fun notebooks() = dao.notebooks().map { all -> all.map { Notebook(it.id, it.name, it.folderId) } }

    override fun pages(notebookId: String) =
        dao.pages(notebookId).map { all ->
            all.map { NotePage(it.id, it.notebookId, it.position, it.title, PageTemplate.valueOf(it.template)) }
        }

    override suspend fun save(notebook: Notebook) = dao.save(NotebookEntity(notebook.id, notebook.name, notebook.folderId))

    override suspend fun save(page: NotePage) =
        dao.save(NotePageEntity(page.id, page.notebookId, page.position, page.title, page.template.name))

    override suspend fun delete(notebookId: String) = dao.delete(notebookId)

    override suspend fun deletePage(pageId: String) = dao.deletePage(pageId)

    override suspend fun search(words: String): List<NoteHit> {
        if (words.isBlank()) return emptyList()
        // The student's % and _ are letters, not wildcards.
        val like =
            "%" +
                words
                    .trim()
                    .replace("\\", "\\\\")
                    .replace("%", "\\%")
                    .replace("_", "\\_") + "%"
        return dao.search(like, MOST_HITS).map {
            NoteHit(it.notebookId, it.notebookName, it.pageId, it.pageTitle, it.position, it.words)
        }
    }
}
