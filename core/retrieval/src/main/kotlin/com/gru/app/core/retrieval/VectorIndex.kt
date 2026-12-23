package com.gru.app.core.retrieval

import com.gru.app.core.database.VectorStore
import com.gru.app.core.model.SearchFilter
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val SCALE = 127
private const val PAGE = 500
private val CLOSEST = compareByDescending<Neighbour> { it.similarity }.thenBy { it.chunkId }

/** A chunk and how close its vector is to the query's (cosine, -1 to 1). */
data class Neighbour(
    val chunkId: Long,
    val similarity: Float,
)

interface VectorIndex {
    /** The closest [limit] chunks, closest first. */
    suspend fun nearest(
        query: FloatArray,
        filter: SearchFilter,
        limit: Int,
    ): List<Neighbour>
}

/** Vectors are kept as one byte per dimension, a quarter of the size of floats. */
fun quantize(vector: FloatArray) = ByteArray(vector.size) { (vector[it] * SCALE).roundToInt().coerceIn(-SCALE, SCALE).toByte() }

/** Compares the query with every stored vector: exact, and quick enough for a student's library (Part 1.7). */
class FlatVectorIndex(
    private val store: VectorStore,
    /** Read at each search, as the installed model can change. */
    private val model: () -> String,
    private val pageSize: Int = PAGE,
) : VectorIndex {
    override suspend fun nearest(
        query: FloatArray,
        filter: SearchFilter,
        limit: Int,
    ): List<Neighbour> {
        val key = model()
        var best = emptyList<Neighbour>()
        var after = 0L
        // A page at a time, keeping only the closest so far.
        do {
            val page = store.vectors(key, filter, after, pageSize)
            val scored = page.filter { it.vector.size == query.size }.map { Neighbour(it.chunkId, cosine(query, it.vector)) }
            best = (best + scored).sortedWith(CLOSEST).take(limit)
            after = page.lastOrNull()?.chunkId ?: after
        } while (page.size == pageSize)
        return best
    }

    private fun cosine(
        query: FloatArray,
        stored: ByteArray,
    ): Float {
        var dot = 0f
        var a = 0f
        var b = 0f
        for (i in query.indices) {
            val s = stored[i].toFloat()
            dot += query[i] * s
            a += query[i] * query[i]
            b += s * s
        }
        return if (a == 0f || b == 0f) 0f else dot / sqrt(a * b)
    }
}
