package com.gru.app.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.SkipQueryVerification
import androidx.room.Transaction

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
    /** The full-text index points at this, so it has to be a real column that VACUUM cannot renumber. */
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
)

internal data class SearchRow(
    val title: String,
    val documentId: String,
    val page: Int,
    val position: Int,
    val heading: String?,
    val text: String,
    val snippet: String,
    val weight: Double,
)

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

    @Query("DELETE FROM document_chunk WHERE documentId = :documentId")
    suspend fun deleteChunks(documentId: String)

    @Transaction
    suspend fun replaceChunks(
        documentId: String,
        chunks: List<ChunkEntity>,
    ) {
        deleteChunks(documentId)
        insertChunks(chunks)
    }

    @Query("SELECT COUNT(*) FROM document_chunk WHERE documentId = :documentId")
    suspend fun chunkCount(documentId: String): Int

    /** bm25 is lower for better matches; a heading word counts double. Char 2 and 3 are MATCH_START and MATCH_END. */
    @SkipQueryVerification // Room does not know the FTS5 table
    @Query(
        "SELECT d.title AS title, c.documentId AS documentId, c.page AS page, c.position AS position, " +
            "c.heading AS heading, c.text AS text, " +
            "snippet(chunk_index, 1, char(2), char(3), '…', 24) AS snippet, " +
            "bm25(chunk_index, 2.0, 1.0) AS weight " +
            "FROM chunk_index JOIN document_chunk c ON c.id = chunk_index.rowid " +
            "JOIN document d ON d.id = c.documentId " +
            "WHERE chunk_index MATCH :match AND d.state = 'READY' AND (:documentId IS NULL OR c.documentId = :documentId) " +
            "ORDER BY weight, c.documentId, c.position LIMIT :limit",
    )
    suspend fun search(
        match: String,
        documentId: String?,
        limit: Int,
    ): List<SearchRow>
}
