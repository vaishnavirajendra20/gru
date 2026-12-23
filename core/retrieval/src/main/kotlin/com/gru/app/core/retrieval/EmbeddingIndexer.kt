package com.gru.app.core.retrieval

import com.gru.app.core.aiapi.EmbedKind
import com.gru.app.core.aiapi.EmbeddingProvider
import com.gru.app.core.common.AppResult
import com.gru.app.core.database.VectorStore
import com.gru.app.core.model.AppError
import com.gru.app.core.model.EmbeddingSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val BATCH = 8

/** Every provider gives vectors of length 1, stored as one byte a dimension. */
private const val NORMALIZATION = "l2,int8"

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

    /** Put off for heat or battery; it continues later. */
    data class Paused(
        val done: Int,
        val total: Int,
    ) : IndexStatus
}

/**
 * Gives every chunk a vector, in small batches in [scope], so that leaving a screen does not stop it. Each batch is
 * saved as it is done, so an interrupted run continues where it stopped.
 */
class EmbeddingIndexer(
    private val store: VectorStore,
    private val provider: EmbeddingProvider,
    private val scope: CoroutineScope,
    /** Asked before every batch. */
    private val mayIndex: suspend () -> Boolean = { true },
    private val onPaused: () -> Unit = {},
    private val now: () -> Long = System::currentTimeMillis,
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
        // Read once: a model swapped during the run is picked up by the next one.
        val key = provider.vectorKey
        store.record(EmbeddingSet(key, provider.modelId, provider.modelVersion, provider.dimensions, NORMALIZATION, now()))
        val total = store.pendingCount(key)
        var done = 0
        while (true) {
            val batch = store.pending(key, BATCH)
            if (batch.isEmpty()) {
                // Only now that everything has a new vector are those of an earlier model thrown away.
                store.keepOnly(key)
                return IndexStatus.Ready
            }
            if (!mayIndex()) {
                onPaused()
                return IndexStatus.Paused(done, total)
            }
            state.value = IndexStatus.Working(done, total)
            val texts = batch.map { chunk -> listOfNotNull(chunk.heading, chunk.text).joinToString("\n") }
            when (val made = provider.embed(texts, EmbedKind.PASSAGE)) {
                is AppResult.Err -> return IndexStatus.Unavailable(made.error)
                is AppResult.Ok -> batch.zip(made.value) { chunk, v -> store.save(chunk.id, key, quantize(v)) }
            }
            done += batch.size
        }
    }
}
