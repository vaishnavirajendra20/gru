package com.gru.app.core.retrieval

import com.gru.app.core.aiapi.EmbedKind
import com.gru.app.core.aiapi.EmbeddingProvider
import com.gru.app.core.common.AppResult
import com.gru.app.core.database.PendingChunk
import com.gru.app.core.database.StoredChunk
import com.gru.app.core.database.StoredVector
import com.gru.app.core.database.VectorStore
import com.gru.app.core.model.EmbeddingSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private class Vectors(
    private val chunks: Int,
) : VectorStore {
    val saved = mutableSetOf<Pair<Long, String>>()
    val records = mutableListOf<EmbeddingSet>()

    override suspend fun record(set: EmbeddingSet) {
        if (records.none { it.key == set.key }) records += set
    }

    override suspend fun sets() = records.toList()

    override suspend fun keepOnly(model: String) {
        saved.removeAll { it.second != model }
        records.removeAll { it.key != model }
    }

    private fun missing(model: String) = (1L..chunks).filterNot { it to model in saved }

    override suspend fun pending(
        model: String,
        limit: Int,
    ) = missing(model).take(limit).map { PendingChunk(it, null, "text $it") }

    override suspend fun pendingCount(model: String) = missing(model).size

    override suspend fun save(
        chunkId: Long,
        model: String,
        vector: ByteArray,
    ) {
        saved += chunkId to model
    }

    override suspend fun vectors(
        model: String,
        documentId: String?,
    ) = emptyList<StoredVector>()

    override suspend fun chunks(ids: List<Long>) = emptyList<StoredChunk>()
}

private class Model : EmbeddingProvider {
    override val modelId = "m"
    override var modelVersion = "1"
    override val dimensions = 2
    override val maxTokens = 8

    override fun countTokens(text: String) = text.length

    override suspend fun embed(
        texts: List<String>,
        kind: EmbedKind,
    ) = AppResult.Ok(texts.map { floatArrayOf(1f, 0f) })
}

@OptIn(ExperimentalCoroutinesApi::class)
class EmbeddingIndexerTest {
    private val store = Vectors(20)
    private val model = Model()

    @Test
    fun aNewModelVersionMakesEveryVectorAgainAndDropsTheOldOnes() =
        runTest {
            val indexer = EmbeddingIndexer(store, model, CoroutineScope(UnconfinedTestDispatcher(testScheduler)), now = { 7 })
            indexer.update().join()
            assertEquals(IndexStatus.Ready, indexer.status.value)
            assertEquals(listOf(EmbeddingSet("m@1", "m", "1", 2, "l2,int8", 7)), store.records)

            model.modelVersion = "2"
            indexer.update().join()
            assertEquals((1L..20).map { it to "m@2" }.toSet(), store.saved)
            assertEquals(listOf("m@2"), store.records.map { it.key })
        }

    @Test
    fun apausedRunKeepsWhatItMadeAndContinuesLater() =
        runTest {
            var batches = 1
            var paused = 0
            val indexer =
                EmbeddingIndexer(
                    store,
                    model,
                    CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
                    mayIndex = { batches-- > 0 },
                    onPaused = { paused++ },
                )
            indexer.update().join()
            assertEquals(IndexStatus.Paused(8, 20), indexer.status.value)
            assertEquals(8 to 1, store.saved.size to paused)

            batches = 5
            indexer.update().join()
            assertEquals(IndexStatus.Ready, indexer.status.value)
            assertEquals(20, store.saved.size)
        }
}
