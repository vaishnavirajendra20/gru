package com.gru.app.core.teaching

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The teaching mode the student chose. [save] keeps it between runs of the app. */
class TeachingSettings(
    saved: String?,
    private val save: (String) -> Unit,
) {
    private val chosen = MutableStateFlow(TeachingMode.of(saved))
    val mode: StateFlow<TeachingMode> = chosen.asStateFlow()

    fun choose(mode: TeachingMode) {
        chosen.value = mode
        save(mode.id)
    }
}
