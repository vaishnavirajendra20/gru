package com.gru.app.core.database

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.SkipQueryVerification
import androidx.room.Transaction
import androidx.room.Update

@Entity(
    tableName = "document_chunk",
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("documentId", "position", unique = true)],
)
internal data class ChunkEntity(
    val documentId: String,
    val page: Int,
    val position: Int,
    val heading: String?,
    val text: String,
    @ColumnInfo(defaultValue = "") val chunkId: String = "",
    @ColumnInfo(defaultValue = "1") val version: Int = 1,
    val sectionId: Int? = null,
    @ColumnInfo(defaultValue = "") val sectionPath: String = "",
    @ColumnInfo(defaultValue = "PARAGRAPH") val blockType: String = "PARAGRAPH",
    val confidence: Float? = null,
    val previousId: String? = null,
    val nextId: String? = null,
    @ColumnInfo(defaultValue = "") val contentHash: String = "",
    @ColumnInfo(defaultValue = "") val parserVersion: String = "",
    @ColumnInfo(defaultValue = "") val chunkerVersion: String = "",
    /** The full-text index points at this, so it has to be a real column that VACUUM cannot renumber. */
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
)

/** Android's SQLite binds at most 999 values in one statement on old versions. */
private const val MAX_BOUND = 900

internal data class SearchRow(
    val title: String,
    @Embedded val chunk: ChunkEntity,
    val snippet: String,
    val weight: Double,
)

/**
 * The chunks a search may return (plan T3.6.5): those of ready documents, of the version in use, inside the filter.
 * `c` is document_chunk and `d` its document.
 */
internal const val SEARCHABLE =
    "d.state = 'READY' AND c.version = d.version AND (:anyDocument OR c.documentId IN (:documents)) " +
        "AND (:anyType OR c.blockType IN (:types)) AND c.page BETWEEN :firstPage AND :lastPage " +
        "AND (:chapter IS NULL OR c.sectionPath = :chapter " +
        "OR substr(c.sectionPath, 1, length(:chapter) + 3) = :chapter || ' > ')"

/**
 * The FTS5 index over chunk headings and text. Room cannot declare FTS5 tables, so it is created by hand, and the
 * triggers keep it in step inside the same transaction as the chunk rows (cascading deletes included).
 */
internal val CHUNK_INDEX_SQL =
    listOf(
        "CREATE VIRTUAL TABLE IF NOT EXISTS chunk_index USING fts5(heading, text, content='document_chunk', " +
            "content_rowid='id', tokenize='porter unicode61 remove_diacritics 2')",
        "CREATE TRIGGER IF NOT EXISTS chunk_added AFTER INSERT ON document_chunk BEGIN " +
            "INSERT INTO chunk_index(rowid, heading, text) VALUES (new.id, new.heading, new.text); END",
        "CREATE TRIGGER IF NOT EXISTS chunk_removed AFTER DELETE ON document_chunk BEGIN " +
            "INSERT INTO chunk_index(chunk_index, rowid, heading, text) " +
            "VALUES ('delete', old.id, old.heading, old.text); END",
    )

@Dao
internal interface ChunkDao {
    @Insert
    suspend fun insertChunks(chunks: List<ChunkEntity>)

    @Query("SELECT * FROM document_chunk WHERE documentId = :documentId ORDER BY position")
    suspend fun chunks(documentId: String): List<ChunkEntity>

    @Query("DELETE FROM document_chunk WHERE id IN (:ids)")
    suspend fun deleteChunks(ids: List<Long>)

    /** Moves every chunk out of the way, so that new positions cannot collide with old ones. */
    @Query("UPDATE document_chunk SET position = -position - 1 WHERE documentId = :documentId")
    suspend fun parkPositions(documentId: String)

    @Update
    suspend fun update(chunks: List<ChunkEntity>)

    @Query(
        "SELECT * FROM document_chunk WHERE documentId = :documentId AND position BETWEEN :from AND :to ORDER BY position",
    )
    suspend fun range(
        documentId: String,
        from: Int,
        to: Int,
    ): List<ChunkEntity>

    @Query("SELECT * FROM document_chunk WHERE documentId = :documentId AND sectionId = :sectionId ORDER BY position")
    suspend fun section(
        documentId: String,
        sectionId: Int,
    ): List<ChunkEntity>

    /**
     * A chunk whose page, heading and text did not change keeps its row, and with it its row id and vector; its
     * other details are brought up to date. Only the others are removed or added (plan T3.1.7).
     */
    @Transaction
    suspend fun replaceChunks(
        documentId: String,
        chunks: List<ChunkEntity>,
    ) {
        val old = chunks(documentId).groupByTo(mutableMapOf()) { Triple(it.page, it.heading, it.text) }
        parkPositions(documentId)
        val added = mutableListOf<ChunkEntity>()
        val kept = mutableListOf<ChunkEntity>()
        for (chunk in chunks) {
            val same = old[Triple(chunk.page, chunk.heading, chunk.text)]?.removeFirstOrNull()
            if (same == null) added += chunk else kept += chunk.copy(id = same.id)
        }
        old.values
            .flatten()
            .map { it.id }
            .chunked(MAX_BOUND)
            .forEach { deleteChunks(it) }
        update(kept)
        insertChunks(added)
    }

    @Query("SELECT COUNT(*) FROM document_chunk WHERE documentId = :documentId")
    suspend fun chunkCount(documentId: String): Int

    /** bm25 is lower for better matches; a heading word counts double. Char 2 and 3 are MATCH_START and MATCH_END. */
    @Query(
        "SELECT d.title AS title, c.* FROM document_chunk c JOIN document d ON d.id = c.documentId " +
            "WHERE $SEARCHABLE ORDER BY c.documentId, c.position LIMIT :limit",
    )
    @Suppress("LongParameterList") // Room cannot bind the fields of one object
    suspend fun passages(
        anyDocument: Boolean,
        documents: List<String>,
        anyType: Boolean,
        types: List<String>,
        firstPage: Int,
        lastPage: Int,
        chapter: String?,
        limit: Int,
    ): List<ChunkRow>

    @SkipQueryVerification // Room does not know the FTS5 table
    @Query(
        "SELECT d.title AS title, c.*, " +
            "snippet(chunk_index, 1, char(2), char(3), '…', 24) AS snippet, " +
            "bm25(chunk_index, 2.0, 1.0) AS weight " +
            "FROM chunk_index JOIN document_chunk c ON c.id = chunk_index.rowid " +
            "JOIN document d ON d.id = c.documentId " +
            "WHERE chunk_index MATCH :match AND $SEARCHABLE ORDER BY weight, c.documentId, c.position LIMIT :limit",
    )
    @Suppress("LongParameterList") // Room cannot bind the fields of one object
    suspend fun search(
        match: String,
        anyDocument: Boolean,
        documents: List<String>,
        anyType: Boolean,
        types: List<String>,
        firstPage: Int,
        lastPage: Int,
        chapter: String?,
        limit: Int,
    ): List<SearchRow>
}
