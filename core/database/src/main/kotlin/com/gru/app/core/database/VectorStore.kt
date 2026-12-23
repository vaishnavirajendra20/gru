package com.gru.app.core.database

import android.content.Context
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.EmbeddingSet
import com.gru.app.core.model.SearchFilter

/** A chunk that still needs a vector. */
data class PendingChunk(
    val id: Long,
    val heading: String?,
    val text: String,
)

class StoredVector(
    val chunkId: Long,
    val vector: ByteArray,
)

data class StoredChunk(
    val id: Long,
    val documentTitle: String,
    val chunk: DocumentChunk,
)

/** Chunk vectors, keyed by the model that made them; removed with their chunks. */
interface VectorStore {
    /** Records what made a set of vectors, unless it is already recorded. */
    suspend fun record(set: EmbeddingSet)

    suspend fun sets(): List<EmbeddingSet>

    /** Removes the vectors and records of every set but [model]'s. */
    suspend fun keepOnly(model: String)

    /** Chunks of ready documents without a vector from [model], in reading order. */
    suspend fun pending(
        model: String,
        limit: Int,
    ): List<PendingChunk>

    suspend fun pendingCount(model: String): Int

    suspend fun save(
        chunkId: Long,
        model: String,
        vector: ByteArray,
    )

    /**
     * A page of the searchable vectors inside [filter], by chunk id, starting after [after]. Reading in pages keeps a
     * large library out of memory.
     */
    suspend fun vectors(
        model: String,
        filter: SearchFilter = SearchFilter(),
        after: Long = 0,
        limit: Int = Int.MAX_VALUE,
    ): List<StoredVector>

    /** In no particular order; ids that no longer exist are left out. */
    suspend fun chunks(ids: List<Long>): List<StoredChunk>

    companion object {
        fun open(context: Context): VectorStore = RoomVectorStore(GruDatabase.shared(context).embeddings())
    }
}

internal class RoomVectorStore(
    private val dao: EmbeddingDao,
) : VectorStore {
    override suspend fun record(set: EmbeddingSet) =
        with(set) { dao.add(EmbeddingSetEntity(key, modelId, modelVersion, dimensions, normalization, createdAt)) }

    override suspend fun sets() =
        dao.sets().map { EmbeddingSet(it.model, it.modelId, it.version, it.dimensions, it.normalization, it.createdAt) }

    override suspend fun keepOnly(model: String) {
        dao.deleteOtherVectors(model)
        dao.deleteOtherSets(model)
    }

    override suspend fun pending(
        model: String,
        limit: Int,
    ) = dao.pending(model, limit).map { PendingChunk(it.id, it.heading, it.text) }

    override suspend fun pendingCount(model: String) = dao.pendingCount(model)

    override suspend fun save(
        chunkId: Long,
        model: String,
        vector: ByteArray,
    ) = dao.save(chunkId, model, vector, checksum(vector))

    override suspend fun vectors(
        model: String,
        filter: SearchFilter,
        after: Long,
        limit: Int,
    ) = dao
        .vectors(
            model,
            filter.documents == null,
            filter.documents.orEmpty().toList(),
            filter.types == null,
            filter.types.orEmpty().map { it.name },
            filter.pages?.first ?: 0,
            filter.pages?.last ?: Int.MAX_VALUE,
            filter.chapter,
            after,
            limit,
        ).map { StoredVector(it.id, it.vector) }

    override suspend fun chunks(ids: List<Long>) =
        dao.chunks(ids).map {
            StoredChunk(it.chunk.id, it.title, it.chunk.toModel())
        }
}
