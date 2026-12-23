package com.gru.app.core.retrieval

import com.gru.app.core.database.VectorStore
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val SCALE = 127

/** A chunk and how close its vector is to the query's (cosine, -1 to 1). */
data class Neighbour(
    val chunkId: Long,
    val similarity: Float,
)

interface VectorIndex {
    /** The closest [limit] chunks, closest first. */
    suspend fun nearest(
        query: FloatArray,
        documentId: String?,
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
) : VectorIndex {
    override suspend fun nearest(
        query: FloatArray,
        documentId: String?,
        limit: Int,
    ): List<Neighbour> =
        store
            .vectors(model(), documentId)
            .filter { it.vector.size == query.size }
            .map { Neighbour(it.chunkId, cosine(query, it.vector)) }
            .sortedWith(compareByDescending<Neighbour> { it.similarity }.thenBy { it.chunkId })
            .take(limit)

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
