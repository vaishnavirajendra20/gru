package com.gru.app.core.retrieval

import com.gru.app.core.aiapi.EmbedKind
import com.gru.app.core.aiapi.EmbeddingProvider
import com.gru.app.core.common.AppResult
import com.gru.app.core.database.VectorStore
import com.gru.app.core.model.SearchFilter
import com.gru.app.core.model.SearchHit
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

private const val DEFAULT_LIMIT = 8
private const val CANDIDATES = 20
private const val SNIPPET_CHARS = 160

/** The usual constant of reciprocal rank fusion: it keeps one first place from outweighing two good places. */
private const val RANK_CONSTANT = 60.0

/** Chunks less similar than this are not offered on meaning alone. DRAFT, from the seed set (D-031). */
const val MIN_SIMILARITY = 0.25f

/**
 * Keyword and vector results merged by rank (plan Part 2.13). Without the search model, and for a quoted phrase,
 * this is keyword search.
 */
class HybridRetriever(
    private val keyword: KeywordRetriever,
    private val provider: EmbeddingProvider,
    private val index: VectorIndex,
    private val store: VectorStore,
) {
    suspend fun search(
        query: String,
        documentId: String? = null,
        limit: Int = DEFAULT_LIMIT,
        filter: SearchFilter = SearchFilter(),
    ): List<SearchHit> =
        coroutineScope {
            val within = filter.within(documentId)
            val words = async { keyword.search(query, limit = CANDIDATES, filter = within) }
            val meaning = if (query.isBlank() || '"' in query) emptyList() else similar(query, limit = CANDIDATES, filter = within)
            fuse(words.await(), meaning).take(limit)
        }

    /** Vector results only, closest first; empty without the model. The score is the cosine similarity. */
    suspend fun similar(
        query: String,
        documentId: String? = null,
        limit: Int = DEFAULT_LIMIT,
        floor: Float = MIN_SIMILARITY,
        filter: SearchFilter = SearchFilter(),
    ): List<SearchHit> {
        val vector = (provider.embed(listOf(query), EmbedKind.QUERY) as? AppResult.Ok)?.value?.single()
        if (vector == null) return emptyList()
        val near = index.nearest(vector, filter.within(documentId), limit).filter { it.similarity >= floor }
        val chunks = store.chunks(near.map { it.chunkId }).associateBy { it.id }
        return near.mapNotNull { neighbour ->
            chunks[neighbour.chunkId]?.let {
                SearchHit(it.documentTitle, it.chunk, start(it.chunk.text), neighbour.similarity.toDouble())
            }
        }
    }

    private fun start(text: String) = if (text.length <= SNIPPET_CHARS) text else text.take(SNIPPET_CHARS).trimEnd() + "…"

    companion object {
        /** A chunk scores the sum of 1 / (60 + its place) over both lists. The keyword snippet is kept. */
        fun fuse(
            words: List<SearchHit>,
            meaning: List<SearchHit>,
        ): List<SearchHit> {
            val scores = LinkedHashMap<Pair<String, Int>, Pair<SearchHit, Double>>()
            for (list in listOf(words, meaning)) {
                list.forEachIndexed { place, hit ->
                    val key = hit.chunk.documentId to hit.chunk.position
                    val (first, score) = scores[key] ?: (hit to 0.0)
                    scores[key] = first to score + 1 / (RANK_CONSTANT + place + 1)
                }
            }
            return scores.values.sortedByDescending { it.second }.map { (hit, score) -> hit.copy(score = score) }
        }
    }
}
