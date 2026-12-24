package com.gru.app.feature.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.teaching.TeachingMode
import com.gru.app.core.teaching.TeachingSettings

private val TeachingMode.label: Int
    get() =
        when (this) {
            TeachingMode.LEARN_WITH_ME -> R.string.mode_learn
            TeachingMode.EXPLAIN_CLEARLY -> R.string.mode_explain
            TeachingMode.PRACTICE -> R.string.mode_practice
            TeachingMode.EXAM_PRACTICE -> R.string.mode_exam
            TeachingMode.QUICK_ANSWER -> R.string.mode_quick
            TeachingMode.DEEP_DIVE -> R.string.mode_deep
        }

/** The mode can be changed at any time (plan T5.2.3). */
@Composable
internal fun ModeChooser(settings: TeachingSettings) {
    val mode by settings.mode.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        FilterChip(false, { open = true }, { Text(stringResource(R.string.mode_chosen, stringResource(mode.label))) })
        DropdownMenu(open, { open = false }) {
            TeachingMode.entries.forEach {
                DropdownMenuItem({ Text(stringResource(it.label)) }, {
                    settings.choose(it)
                    open = false
                })
            }
        }
    }
}

/** "Why this response?" (plan T5.2.5). */
@Composable
internal fun Why(reason: String) {
    if (reason.isBlank()) return
    var shown by rememberSaveable(reason) { mutableStateOf(false) }
    TextButton(onClick = { shown = !shown }) { Text(stringResource(R.string.chat_why)) }
    if (shown) Text(reason, style = MaterialTheme.typography.bodySmall)
}
