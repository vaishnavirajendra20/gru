package com.gru.app.core.retrieval

import com.gru.app.core.database.IndexStore

/** What a check had to repair. */
data class IndexRepair(
    val wordsRebuilt: Boolean,
    val vectorsRemoved: Int,
)

/** Keeps the search indexes true to the stored chunks (plan T3.6.3). */
class IndexKeeper(
    private val index: IndexStore,
    private val indexer: EmbeddingIndexer,
) {
    /** Checks both indexes and repairs what is wrong; call once when the app starts. */
    suspend fun repair(): IndexRepair {
        val damaged = !index.wordsIntact()
        if (damaged) index.rebuildWords()
        val removed = index.removeDamagedVectors()
        if (removed > 0) indexer.update().join()
        return IndexRepair(damaged, removed)
    }

    /** Whether a new document may be called searchable (plan T3.6.4), after one try at repair. */
    suspend fun wordsValid(): Boolean {
        if (index.wordsIntact()) return true
        index.rebuildWords()
        return index.wordsIntact()
    }

    suspend fun rebuildAll() {
        index.rebuildWords()
        index.removeAllVectors()
        indexer.update().join()
    }
}
