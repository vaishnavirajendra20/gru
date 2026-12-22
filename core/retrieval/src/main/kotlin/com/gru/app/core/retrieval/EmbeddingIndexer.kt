package com.gru.app.core.retrieval

import com.gru.app.core.aiapi.EmbedKind
import com.gru.app.core.aiapi.EmbeddingProvider
import com.gru.app.core.common.AppResult
import com.gru.app.core.database.VectorStore
import com.gru.app.core.model.AppError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val BATCH = 8

/** The key vectors are stored under; another model or version starts over. */
val EmbeddingProvider.vectorKey: String get() = "$modelId@$modelVersion"

sealed interface IndexStatus {
    data object Unknown : IndexStatus

    /** Search by meaning is off, for [reason]; keyword search still works. */
    data class Unavailable(
        val reason: AppError,
    ) : IndexStatus

    data class Working(
        val done: Int,
        val total: Int,
    ) : IndexStatus

    data object Ready : IndexStatus
}

/**
 * Gives every chunk a vector, in small batches in [scope], so that leaving a screen does not stop it. Each batch is
 * saved as it is done, so an interrupted run continues where it stopped.
 */
class EmbeddingIndexer(
    private val store: VectorStore,
    private val provider: EmbeddingProvider,
    private val scope: CoroutineScope,
) {
    private val lock = Mutex()
    private val state = MutableStateFlow<IndexStatus>(IndexStatus.Unknown)
    val status: StateFlow<IndexStatus> = state.asStateFlow()

    fun update(): Job = scope.launch { lock.withLock { state.value = index() } }

    suspend fun release() = provider.release()

    private suspend fun index(): IndexStatus {
        // Embedding nothing asks whether the model is there at all.
        val probe = provider.embed(emptyList(), EmbedKind.PASSAGE)
        if (probe is AppResult.Err) return IndexStatus.Unavailable(probe.error)
        val total = store.pendingCount(provider.vectorKey)
        var done = 0
        while (true) {
            val batch = store.pending(provider.vectorKey, BATCH)
            if (batch.isEmpty()) return IndexStatus.Ready
            state.value = IndexStatus.Working(done, total)
            val texts = batch.map { chunk -> listOfNotNull(chunk.heading, chunk.text).joinToString("\n") }
            when (val made = provider.embed(texts, EmbedKind.PASSAGE)) {
                is AppResult.Err -> return IndexStatus.Unavailable(made.error)
                is AppResult.Ok -> batch.zip(made.value) { chunk, v -> store.save(chunk.id, provider.vectorKey, quantize(v)) }
            }
            done += batch.size
        }
    }
}
