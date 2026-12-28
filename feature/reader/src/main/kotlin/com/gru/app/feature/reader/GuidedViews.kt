package com.gru.app.feature.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gru.app.core.model.HelpMove
import com.gru.app.core.model.SearchHit
import com.gru.app.core.retrieval.GroundedResult
import com.gru.app.ui.common.GruOutlinedButton
import com.gru.app.ui.common.MathText

private const val FULL_SOLUTION = 6

internal fun helpLabel(move: HelpMove) =
    when (move) {
        HelpMove.NEXT -> R.string.chat_hint_next
        HelpMove.STUCK -> R.string.chat_hint_stuck
        HelpMove.SHOW -> R.string.chat_hint_show
        HelpMove.CHECK -> R.string.chat_hint_check
    }

/** A hint or the worked solution, with the file's words it rests on. */
@Composable
internal fun Guided(
    result: GroundedResult.Guided,
    onShow: (SearchHit) -> Unit,
) {
    val heading =
        if (result.level >= FULL_SOLUTION) {
            stringResource(R.string.chat_hint_solution)
        } else {
            stringResource(R.string.chat_hint_level, result.level)
        }
    // Level 0 is not a hint at all: practice questions or a note that a diagram was drawn.
    if (result.level > 0) Text(heading, style = MaterialTheme.typography.labelMedium)
    result.checked?.let { Checked(it) }
    MathText(result.text)
    // The badge covers the answer only, so a written solution with numbers says so either way.
    if (result.level >= FULL_SOLUTION && hasNumbers(result.text)) NotChecked()
    Quotes(result.citations, onShow)
    result.why?.let { Why(it) }
}

/** A mistake pointed out with its ground, or a question where none is sure. */
@Composable
internal fun Diagnosed(
    result: GroundedResult.Diagnosed,
    onShow: (SearchHit) -> Unit,
) {
    result.finding?.let { finding ->
        val heading = if (result.citation == null) R.string.chat_mistake else R.string.chat_mistake_maybe
        Text(stringResource(heading, finding.location), style = MaterialTheme.typography.labelMedium)
        if (result.citation == null) Text(finding.evidence)
    }
    result.citation?.let { Quotes(listOf(it), onShow) }
    Text(result.question)
}

/** What the student can do next with the problem; "Check what I typed" sends the text in the question field. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HelpButtons(
    chat: ReaderChat,
    problem: String,
    result: GroundedResult.Guided,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (result.level < FULL_SOLUTION) {
            GruOutlinedButton(onClick = { chat.ask(problem, HelpMove.NEXT) }) { Text(stringResource(helpLabel(HelpMove.NEXT))) }
            TextButton(onClick = { chat.ask(problem, HelpMove.STUCK) }) { Text(stringResource(helpLabel(HelpMove.STUCK))) }
            TextButton(
                onClick = {
                    chat.ask(problem, HelpMove.CHECK, chat.draft.trim())
                    chat.draft = ""
                },
                enabled = chat.draft.isNotBlank(),
            ) { Text(stringResource(helpLabel(HelpMove.CHECK))) }
            TextButton(onClick = { chat.ask(problem, HelpMove.SHOW) }) { Text(stringResource(helpLabel(HelpMove.SHOW))) }
        }
        result.practice?.let { similar ->
            GruOutlinedButton(onClick = { chat.ask(similar) }) { Text(stringResource(R.string.chat_hint_practice, similar)) }
        }
    }
}
