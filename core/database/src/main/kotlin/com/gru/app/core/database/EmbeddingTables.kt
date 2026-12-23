package com.gru.app.core.database

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/** One vector of a chunk for one model; rebuildable from the chunk text. */
@Entity(
    tableName = "chunk_embedding",
    primaryKeys = ["chunkId", "model"],
    foreignKeys = [ForeignKey(ChunkEntity::class, ["id"], ["chunkId"], onDelete = ForeignKey.CASCADE)],
)
internal class EmbeddingEntity(
    val chunkId: Long,
    val model: String,
    val vector: ByteArray,
    @ColumnInfo(defaultValue = "0") val checksum: Long,
)

@Entity(tableName = "embedding_set")
internal data class EmbeddingSetEntity(
    @PrimaryKey val model: String,
    val modelId: String,
    val version: String,
    val dimensions: Int,
    val normalization: String,
    val createdAt: Long,
)

internal class PendingRow(
    val id: Long,
    val heading: String?,
    val text: String,
)

internal class VectorRow(
    val id: Long,
    val vector: ByteArray,
)

internal class ChunkRow(
    val title: String,
    @Embedded val chunk: ChunkEntity,
)

private const val PENDING =
    "FROM document_chunk c JOIN document d ON d.id = c.documentId " +
        "LEFT JOIN chunk_embedding e ON e.chunkId = c.id AND e.model = :model " +
        "WHERE d.state != 'FAILED' AND e.chunkId IS NULL"

@Dao
internal interface EmbeddingDao {
    @Query("SELECT c.id AS id, c.heading AS heading, c.text AS text $PENDING ORDER BY c.documentId, c.position LIMIT :limit")
    suspend fun pending(
        model: String,
        limit: Int,
    ): List<PendingRow>

    @Query("SELECT COUNT(*) $PENDING")
    suspend fun pendingCount(model: String): Int

    /** Keeps the first record, and with it when the set was begun. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(set: EmbeddingSetEntity)

    @Query("SELECT * FROM embedding_set ORDER BY createdAt")
    suspend fun sets(): List<EmbeddingSetEntity>

    @Query("DELETE FROM chunk_embedding WHERE model != :model")
    suspend fun deleteOtherVectors(model: String)

    @Query("DELETE FROM embedding_set WHERE model != :model")
    suspend fun deleteOtherSets(model: String)

    /** Writes nothing when the chunk was removed while its vector was being computed. */
    @Query(
        "INSERT OR REPLACE INTO chunk_embedding (chunkId, model, vector, checksum) " +
            "SELECT :chunkId, :model, :vector, :checksum WHERE EXISTS (SELECT 1 FROM document_chunk WHERE id = :chunkId)",
    )
    suspend fun save(
        chunkId: Long,
        model: String,
        vector: ByteArray,
        checksum: Long,
    )

    @Query(
        "SELECT e.chunkId AS id, e.vector AS vector FROM chunk_embedding e " +
            "JOIN document_chunk c ON c.id = e.chunkId JOIN document d ON d.id = c.documentId " +
            "WHERE e.model = :model AND e.chunkId > :after AND $SEARCHABLE ORDER BY e.chunkId LIMIT :limit",
    )
    @Suppress("LongParameterList") // Room cannot bind the fields of one object
    suspend fun vectors(
        model: String,
        anyDocument: Boolean,
        documents: List<String>,
        anyType: Boolean,
        types: List<String>,
        firstPage: Int,
        lastPage: Int,
        chapter: String?,
        after: Long,
        limit: Int,
    ): List<VectorRow>

    @Query(
        "SELECT d.title AS title, c.* FROM document_chunk c " +
            "JOIN document d ON d.id = c.documentId WHERE c.id IN (:ids)",
    )
    suspend fun chunks(ids: List<Long>): List<ChunkRow>
}
