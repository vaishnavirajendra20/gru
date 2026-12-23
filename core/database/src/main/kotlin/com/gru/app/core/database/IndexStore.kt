package com.gru.app.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Query
import androidx.room.SkipQueryVerification
import androidx.sqlite.SQLiteException
import java.util.zip.CRC32

private const val PAGE = 500

/** A stored vector as the check reads it; [dimensions] is null when its set was never recorded. */
internal class CheckedRow(
    val chunkId: Long,
    val model: String,
    val vector: ByteArray,
    val checksum: Long,
    val dimensions: Int?,
)

@Dao
internal interface IndexDao {
    /** Throws when the word index does not match the chunks or is damaged. */
    @SkipQueryVerification
    @Query("INSERT INTO chunk_index(chunk_index, rank) VALUES('integrity-check', 1)")
    suspend fun checkWords()

    @SkipQueryVerification
    @Query("INSERT INTO chunk_index(chunk_index) VALUES('rebuild')")
    suspend fun rebuildWords()

    @Query(
        "SELECT e.chunkId AS chunkId, e.model AS model, e.vector AS vector, e.checksum AS checksum, " +
            "s.dimensions AS dimensions FROM chunk_embedding e LEFT JOIN embedding_set s ON s.model = e.model " +
            "WHERE e.chunkId > :chunkId OR (e.chunkId = :chunkId AND e.model > :model) " +
            "ORDER BY e.chunkId, e.model LIMIT :limit",
    )
    suspend fun vectorsAfter(
        chunkId: Long,
        model: String,
        limit: Int,
    ): List<CheckedRow>

    @Query("DELETE FROM chunk_embedding WHERE chunkId = :chunkId AND model = :model")
    suspend fun deleteVector(
        chunkId: Long,
        model: String,
    )

    @Query("DELETE FROM chunk_embedding WHERE chunkId NOT IN (SELECT id FROM document_chunk)")
    suspend fun deleteOrphans(): Int

    @Query("DELETE FROM chunk_embedding")
    suspend fun deleteVectors()
}

internal fun checksum(vector: ByteArray): Long = CRC32().apply { update(vector) }.value

/** Checks and repairs what is built from the chunks (plan T3.6.3): the word index and the vectors. */
interface IndexStore {
    suspend fun wordsIntact(): Boolean

    /** Builds the word index again from the stored chunks. */
    suspend fun rebuildWords()

    /** Removes vectors that are damaged or have lost their chunk, so that they are made again. Returns how many. */
    suspend fun removeDamagedVectors(): Int

    suspend fun removeAllVectors()

    companion object {
        fun open(context: Context): IndexStore = RoomIndexStore(GruDatabase.shared(context).indexes())
    }
}

internal class RoomIndexStore(
    private val dao: IndexDao,
) : IndexStore {
    override suspend fun wordsIntact(): Boolean =
        try {
            dao.checkWords()
            true
        } catch (ignored: SQLiteException) {
            false
        }

    override suspend fun rebuildWords() = dao.rebuildWords()

    override suspend fun removeDamagedVectors(): Int {
        var removed = dao.deleteOrphans()
        var last: CheckedRow? = null
        do {
            val page = dao.vectorsAfter(last?.chunkId ?: 0, last?.model.orEmpty(), PAGE)
            page
                .filterNot { checksum(it.vector) == it.checksum && (it.dimensions ?: it.vector.size) == it.vector.size }
                .forEach {
                    dao.deleteVector(it.chunkId, it.model)
                    removed++
                }
            last = page.lastOrNull()
        } while (page.size == PAGE)
        return removed
    }

    override suspend fun removeAllVectors() = dao.deleteVectors()
}
