package com.gru.app.core.database

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import com.gru.app.core.model.Document
import com.gru.app.core.model.Filing
import com.gru.app.core.model.Folder
import com.gru.app.core.model.Footprint
import com.gru.app.core.model.LibraryQuery
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

@Entity(tableName = "folder")
internal data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val parentId: String?,
    val excluded: Boolean,
)

@Entity(
    tableName = "filing",
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("folderId")],
)
internal data class FilingEntity(
    @PrimaryKey val documentId: String,
    val folderId: String?,
    @ColumnInfo(defaultValue = "") val subject: String,
    val archived: Boolean,
    val excluded: Boolean,
)

@Entity(
    tableName = "document_tag",
    primaryKeys = ["documentId", "tag"],
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
)
internal data class TagEntity(
    val documentId: String,
    val tag: String,
)

/** The filters of a [LibraryQuery], shared by the page of documents and the list of their ids. */
private const val MATCHING =
    "FROM document d LEFT JOIN filing f ON f.documentId = d.id WHERE COALESCE(f.archived, 0) = :archived " +
        "AND (:anyFolder OR f.folderId IS :folderId) AND (:type IS NULL OR d.type = :type) " +
        "AND (:subject IS NULL OR f.subject = :subject) AND (:tag IS NULL OR " +
        "EXISTS (SELECT 1 FROM document_tag t WHERE t.documentId = d.id AND t.tag = :tag))"

@Dao
internal interface LibraryDao {
    @Query(
        "SELECT d.* " + MATCHING + " AND (:title = '' OR instr(lower(d.title), lower(:title)) > 0) ORDER BY " +
            "CASE WHEN :sort = 'NAME' THEN d.title END COLLATE NOCASE, " +
            "CASE WHEN :sort = 'LONGEST' THEN d.pageCount END DESC, d.createdAt DESC LIMIT :limit",
    )
    @Suppress("LongParameterList")
    fun page(
        anyFolder: Boolean,
        folderId: String?,
        title: String,
        type: String?,
        subject: String?,
        tag: String?,
        archived: Boolean,
        sort: String,
        limit: Int,
    ): Flow<List<DocumentEntity>>

    @Query("SELECT d.id " + MATCHING)
    @Suppress("LongParameterList")
    suspend fun ids(
        anyFolder: Boolean,
        folderId: String?,
        type: String?,
        subject: String?,
        tag: String?,
        archived: Boolean,
    ): List<String>

    @Query("SELECT * FROM folder ORDER BY name COLLATE NOCASE")
    fun folders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM filing")
    fun filings(): Flow<List<FilingEntity>>

    @Query("SELECT * FROM document_tag")
    fun tags(): Flow<List<TagEntity>>

    @Query("SELECT COUNT(*) FROM document_page WHERE documentId = :id")
    suspend fun pageRows(id: String): Int

    @Query("SELECT COUNT(*) FROM document_chunk WHERE documentId = :id")
    suspend fun passageRows(id: String): Int

    @Query("SELECT COUNT(*) FROM chunk_embedding WHERE chunkId IN (SELECT id FROM document_chunk WHERE documentId = :id)")
    suspend fun vectorRows(id: String): Int
}

/** Changes to folders, filing and tags. */
@Dao
internal interface FilingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(folder: FolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(filing: FilingEntity)

    @Insert
    suspend fun add(tags: List<TagEntity>)

    @Query("DELETE FROM document_tag WHERE documentId = :documentId")
    suspend fun clearTags(documentId: String)

    @Transaction
    suspend fun file(
        filing: FilingEntity,
        tags: List<TagEntity>,
    ) {
        save(filing)
        clearTags(filing.documentId)
        add(tags)
    }

    @Query("UPDATE folder SET parentId = (SELECT parentId FROM folder WHERE id = :id) WHERE parentId = :id")
    suspend fun raiseFolders(id: String)

    @Query("UPDATE filing SET folderId = (SELECT parentId FROM folder WHERE id = :id) WHERE folderId = :id")
    suspend fun raiseDocuments(id: String)

    @Query("UPDATE notebook SET folderId = (SELECT parentId FROM folder WHERE id = :id) WHERE folderId = :id")
    suspend fun raiseNotebooks(id: String)

    @Query("DELETE FROM folder WHERE id = :id")
    suspend fun delete(id: String)

    /** What was in the folder moves up into the folder that held it; no document is removed. */
    @Transaction
    suspend fun removeFolder(id: String) {
        raiseFolders(id)
        raiseDocuments(id)
        raiseNotebooks(id)
        delete(id)
    }
}

/** Folders, subjects, tags and the filtered, paged list of documents (Part 4.2). */
interface LibraryStore {
    /** The first [limit] documents that match; ask for more by raising it. */
    fun page(
        query: LibraryQuery,
        limit: Int,
    ): Flow<List<Document>>

    /** Every matching document id, whatever its title: what a text search looks in. */
    suspend fun ids(query: LibraryQuery): Set<String>

    fun folders(): Flow<List<Folder>>

    /** By document id; documents never filed are not in it. */
    fun filings(): Flow<Map<String, Filing>>

    suspend fun save(folder: Folder)

    suspend fun file(filing: Filing)

    suspend fun removeFolder(id: String)

    suspend fun footprint(documentId: String): Footprint

    companion object {
        fun open(context: Context): LibraryStore = GruDatabase.shared(context).let { RoomLibraryStore(it.library(), it.filing()) }
    }
}

internal class RoomLibraryStore(
    private val dao: LibraryDao,
    private val changes: FilingDao,
) : LibraryStore {
    override fun page(
        query: LibraryQuery,
        limit: Int,
    ) = with(query) {
        dao
            .page(anyFolder, folderId, title.trim(), type?.name, subject, tag, archived, sort.name, limit)
            .map { all -> all.map { it.toModel() } }
    }

    override suspend fun ids(query: LibraryQuery) = with(query) { dao.ids(anyFolder, folderId, type?.name, subject, tag, archived).toSet() }

    override fun folders() = dao.folders().map { all -> all.map { Folder(it.id, it.name, it.parentId, it.excluded) } }

    override fun filings() =
        combine(dao.filings(), dao.tags()) { filings, tags ->
            val tagged = tags.groupBy({ it.documentId }, { it.tag })
            val filed = filings.associate { it.documentId to Filing(it.documentId, it.folderId, it.subject, it.archived, it.excluded) }
            (filed.keys + tagged.keys).associateWith { id ->
                (filed[id] ?: Filing(id)).copy(tags = tagged[id].orEmpty().toSortedSet())
            }
        }

    override suspend fun save(folder: Folder) = changes.save(FolderEntity(folder.id, folder.name, folder.parentId, folder.excluded))

    override suspend fun file(filing: Filing) =
        with(filing) {
            changes.file(
                FilingEntity(documentId, folderId, subject.trim(), archived, excluded),
                tags
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .map { TagEntity(documentId, it) },
            )
        }

    override suspend fun removeFolder(id: String) = changes.removeFolder(id)

    override suspend fun footprint(documentId: String) =
        Footprint(dao.pageRows(documentId), dao.passageRows(documentId), dao.vectorRows(documentId))
}
