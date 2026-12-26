package com.gru.app.feature.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.selection.SelectionContainer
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
import com.gru.app.core.model.Depth
import com.gru.app.core.teaching.TeachingMode
import com.gru.app.core.teaching.TeachingSettings
import com.gru.app.core.teaching.stepped
import com.gru.app.ui.common.MathText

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

/** The last answer again, one step simpler or deeper; asking says something about the level wanted. */
internal fun ReaderViewModel.answerAgain(deeper: Boolean) {
    val from =
        chat.turns.value
            .lastOrNull()
            ?.depth ?: teaching.estimate
    teaching.asked(deeper)
    chat.retry(stepped(from, deeper))
}

/** The same answer, one step simpler or deeper. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Again(onAgain: (deeper: Boolean) -> Unit) {
    FlowRow {
        TextButton(onClick = { onAgain(false) }) { Text(stringResource(R.string.chat_simpler)) }
        TextButton(onClick = { onAgain(true) }) { Text(stringResource(R.string.chat_deeper)) }
    }
}

private val Depth?.label: Int
    get() =
        when (this) {
            null -> R.string.level_auto
            Depth.BEGINNER -> R.string.level_beginner
            Depth.INTERMEDIATE -> R.string.level_intermediate
            Depth.ADVANCED -> R.string.level_advanced
            Depth.EXAM -> R.string.level_exam
            Depth.REVISION -> R.string.level_revision
        }

/** The level to explain at; "automatic" follows what the student asks for. */
@Composable
internal fun LevelChooser(settings: TeachingSettings) {
    val level by settings.level.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        FilterChip(false, { open = true }, { Text(stringResource(R.string.level_chosen, stringResource(level.label))) })
        DropdownMenu(open, { open = false }) {
            (listOf(null) + Depth.entries).forEach {
                DropdownMenuItem({ Text(stringResource(it.label)) }, {
                    settings.chooseLevel(it)
                    open = false
                })
            }
        }
    }
}

/** A shortened text, as a paragraph or one line for each sentence (plan T5.4.2). */
@Composable
internal fun Shortened(text: String) {
    var bullets by rememberSaveable { mutableStateOf(false) }
    MathText(if (bullets) bulleted(text) else text)
    TextButton(onClick = { bullets = !bullets }) {
        Text(stringResource(if (bullets) R.string.chat_paragraph else R.string.chat_bullets))
    }
}

private val SENTENCE_END = Regex("""(?<=[.!?])\s+""")

internal fun bulleted(text: String) = text.trim().split(SENTENCE_END).joinToString("\n") { "• $it" }

/** "Why this response?" (plan T5.2.5). */
@Composable
internal fun Why(reason: String) {
    if (reason.isBlank()) return
    var shown by rememberSaveable(reason) { mutableStateOf(false) }
    TextButton(onClick = { shown = !shown }) { Text(stringResource(R.string.chat_why)) }
    if (shown) Text(reason, style = MaterialTheme.typography.bodySmall)
}
