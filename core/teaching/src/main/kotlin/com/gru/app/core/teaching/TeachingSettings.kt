package com.gru.app.core.teaching

import com.gru.app.core.model.Depth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val MODE = "mode"
private const val LEVEL = "level"
private const val LEAN = "lean"
private const val MOST_LEAN = 3

/** What the student chose about being taught. [load] and [save] keep it between runs of the app. */
class TeachingSettings(
    load: (key: String) -> String?,
    private val save: (key: String, value: String) -> Unit,
) {
    private val chosenMode = MutableStateFlow(TeachingMode.of(load(MODE)))
    val mode: StateFlow<TeachingMode> = chosenMode.asStateFlow()

    private val chosenLevel = MutableStateFlow(Depth.entries.firstOrNull { it.name == load(LEVEL) })

    /** Null while the level follows the student's own requests. */
    val level: StateFlow<Depth?> = chosenLevel.asStateFlow()

    private var lean = load(LEAN)?.toIntOrNull() ?: 0

    val estimate: Depth get() = estimatedLevel(chosenLevel.value, lean)

    fun choose(mode: TeachingMode) {
        chosenMode.value = mode
        save(MODE, mode.id)
    }

    fun chooseLevel(level: Depth?) {
        chosenLevel.value = level
        save(LEVEL, level?.name.orEmpty())
    }

    /** The student asked for something simpler or deeper. */
    fun asked(deeper: Boolean) {
        lean = (lean + if (deeper) 1 else -1).coerceIn(-MOST_LEAN, MOST_LEAN)
        save(LEAN, lean.toString())
    }
}
