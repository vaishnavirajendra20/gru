package com.gru.app.feature.reader

import androidx.compose.ui.input.key.Key
import com.gru.app.core.model.StudyAction

/** What a key press on an attached keyboard asks of the reader (UX spec 6.3). */
internal sealed interface Shortcut {
    data class Study(
        val action: StudyAction,
    ) : Shortcut

    data object Find : Shortcut

    data object ToggleChat : Shortcut

    data object Close : Shortcut
}

internal fun shortcut(
    key: Key,
    ctrl: Boolean,
    shift: Boolean,
): Shortcut? =
    when {
        !ctrl -> Shortcut.Close.takeIf { key == Key.Escape }
        shift -> shifted(key)
        else -> plain(key)
    }

private fun shifted(key: Key): Shortcut? =
    when (key) {
        Key.E -> Shortcut.Study(StudyAction.EXPAND)
        Key.S -> Shortcut.Study(StudyAction.SHORTEN)
        else -> null
    }

private fun plain(key: Key): Shortcut? =
    when (key) {
        Key.E -> Shortcut.Study(StudyAction.EXPLAIN)
        Key.K -> Shortcut.Study(StudyAction.ASK)
        Key.T -> Shortcut.Study(StudyAction.TEST)
        Key.F -> Shortcut.Find
        Key.B -> Shortcut.ToggleChat
        else -> null
    }
