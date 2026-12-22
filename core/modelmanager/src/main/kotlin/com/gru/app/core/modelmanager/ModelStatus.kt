package com.gru.app.core.modelmanager

import com.gru.app.core.model.AppError
import com.gru.app.core.model.CatalogueModel

/** Where a catalogue model is on its way into memory. */
sealed interface ModelState {
    data object NotInstalled : ModelState

    data class Importing(
        val doneBytes: Long,
    ) : ModelState

    data object Installed : ModelState

    data class Checking(
        val doneBytes: Long,
    ) : ModelState

    data object Loading : ModelState

    data object Loaded : ModelState
}

/** [error] is why the last action failed; [state] is where the model was left, so the student can try again. */
data class ModelStatus(
    val model: CatalogueModel,
    val state: ModelState = ModelState.NotInstalled,
    val licenceAccepted: Boolean = false,
    val error: AppError? = null,
    /** The version that [state] is about and that Load would use; [model] is the newest one. */
    val active: CatalogueModel = model,
    /** Another installed version to switch to, which is how a bad update is rolled back. */
    val other: CatalogueModel? = null,
    val updateAvailable: Boolean = false,
    val fit: Fit = Fit.GOOD,
    val recommended: Boolean = false,
)
