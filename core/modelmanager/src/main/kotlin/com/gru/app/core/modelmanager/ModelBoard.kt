package com.gru.app.core.modelmanager

import com.gru.app.core.common.ContentFreeLogger
import com.gru.app.core.model.AppError
import com.gru.app.core.model.CatalogueModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The statuses the UI watches. */
internal class ModelBoard(
    catalogue: List<CatalogueModel>,
    private val logger: ContentFreeLogger,
) {
    private val state = MutableStateFlow(catalogue.map { ModelStatus(it) })

    val models: StateFlow<List<ModelStatus>> = state.asStateFlow()

    fun status(id: String): ModelStatus = state.value.first { it.model.asset.id == id }

    fun change(
        id: String,
        edit: (ModelStatus) -> ModelStatus,
    ) {
        state.update { all -> all.map { if (it.model.asset.id == id) edit(it) else it } }
    }

    fun fail(
        id: String,
        error: AppError,
    ) {
        change(id) { it.copy(error = error) }
        logger.event("model_error", id = id, error = error)
    }

    /** Publishes progress once per [PROGRESS_STEP] bytes, not once per buffer. */
    fun progress(
        id: String,
        step: (Long) -> ModelState,
    ): (Long) -> Unit {
        var shown = 0L
        return { done ->
            if (done - shown >= PROGRESS_STEP) {
                shown = done
                change(id) { it.copy(state = step(done)) }
            }
        }
    }

    fun markUnloaded() {
        state.update { all -> all.map { if (it.state == ModelState.Loaded) it.copy(state = ModelState.Installed) else it } }
    }

    private companion object {
        const val PROGRESS_STEP = 4L * 1024 * 1024
    }
}
