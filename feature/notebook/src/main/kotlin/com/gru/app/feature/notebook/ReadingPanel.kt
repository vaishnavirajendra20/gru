package com.gru.app.feature.notebook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.handwriting.wholeLines
import com.gru.app.core.model.AppError
import com.gru.app.core.model.Latex
import com.gru.app.core.model.ReadLine
import com.gru.app.core.model.ReadingKind
import com.gru.app.ui.common.GruButton
import com.gru.app.ui.common.GruOutlinedButton
import com.gru.app.ui.common.SureButton

/** Below this the student is asked to look at the line. */
private const val SURE = 0.85f

/**
 * Reading the drawing's handwriting (UX spec 6.2): nothing is read until a button here is pressed, what is read is
 * shown to be put right, and nothing is done with it until the student has said it is right.
 */
@Composable
internal fun ReadingPanel(
    drawing: Drawing,
    viewModel: ReadingViewModel = hiltViewModel(),
) {
    val state by viewModel.shown.collectAsStateWithLifecycle()
    LaunchedEffect(drawing.key) { viewModel.open(drawing.key) }
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 340.dp)
            .verticalScroll(rememberScrollState())
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val busy = state.busy
        if (busy == null) {
            Choices(drawing, viewModel)
        } else {
            Text(stringResource(R.string.read_busy, busy.first + 1, maxOf(busy.second, 1)))
            TextButton(onClick = viewModel::cancel) { Text(stringResource(R.string.read_cancel)) }
        }
        state.error?.let { Text(stringResource(said(it)), color = MaterialTheme.colorScheme.error) }
        if (state.drawings.isEmpty()) return@Column
        Lines(state, viewModel)
        if (state.confirmed) Actions(drawing, state)
    }
}

/** What will be read, said before anything is (plan T8.6.1), and the two ways of reading it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choices(
    drawing: Drawing,
    viewModel: ReadingViewModel,
) {
    val session = drawing.session
    val chosen = session.selected.ifEmpty { null }
    Text(
        chosen?.let { stringResource(R.string.read_scope_chosen, it.size) } ?: stringResource(R.string.read_scope_all),
        style = MaterialTheme.typography.labelMedium,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GruButton(onClick = { viewModel.read(session.shown, ReadingKind.TEXT, chosen) }) {
            Text(stringResource(R.string.read_words))
        }
        GruButton(onClick = { viewModel.read(session.shown, ReadingKind.MATHS, chosen) }) {
            Text(stringResource(R.string.read_maths))
        }
        if (chosen != null) {
            GruOutlinedButton(onClick = { session.selected = wholeLines(session.shown, chosen) }) {
                Text(stringResource(R.string.read_whole_lines))
            }
        }
        TextButton(onClick = { viewModel.readAll(ReadingKind.TEXT) }) { Text(stringResource(R.string.read_all_words)) }
        TextButton(onClick = { viewModel.readAll(ReadingKind.MATHS) }) { Text(stringResource(R.string.read_all_maths)) }
        FilterChip(
            drawing.asFirstDrawn,
            { drawing.asFirstDrawn = !drawing.asFirstDrawn },
            { Text(stringResource(R.string.read_as_first_drawn)) },
        )
    }
}

@Composable
private fun Lines(
    state: ReadingState,
    viewModel: ReadingViewModel,
) {
    Text(stringResource(R.string.read_heading), style = MaterialTheme.typography.titleSmall)
    // The maths reader is often wrong without knowing it (stage 8 report), so no line of it is passed as sure.
    if (state.drawings.any { it.reading.kind == ReadingKind.MATHS }) Text(stringResource(R.string.read_check_maths))
    state.drawings.forEachIndexed { at, one ->
        if (one.page > 0) Text(stringResource(R.string.read_page, one.page), style = MaterialTheme.typography.labelMedium)
        if (one.reading.lines.isEmpty()) Text(stringResource(R.string.read_nothing))
        one.reading.lines.forEachIndexed { index, line ->
            Line(index, line, one.reading.kind) { viewModel.correct(at, index, it) }
        }
    }
    if (state.confirmed) {
        Text(stringResource(R.string.read_confirmed))
    } else if (state.drawings.any { it.reading.lines.isNotEmpty() }) {
        GruButton(onClick = viewModel::confirm) { Text(stringResource(R.string.read_confirm)) }
    }
    SureButton(stringResource(R.string.read_delete), onSure = viewModel::delete)
}

@Composable
private fun Line(
    index: Int,
    line: ReadLine,
    kind: ReadingKind,
    change: (String) -> Unit,
) {
    val note =
        when {
            line.corrected != null -> {
                null
            }

            line.read.isEmpty() -> {
                stringResource(R.string.read_unreadable)
            }

            line.doubtful.isNotEmpty() -> {
                stringResource(
                    R.string.read_unsure_of,
                    line.doubtful.joinToString("  ") { line.read.substring(it) },
                )
            }

            line.confidence < SURE -> {
                stringResource(R.string.read_check)
            }

            else -> {
                null
            }
        }
    val symbols = if (kind == ReadingKind.MATHS && line.text.isNotBlank()) Latex.symbols(line.text) else null
    OutlinedTextField(
        line.text,
        change,
        Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.read_line, index + 1)) },
        supportingText = listOfNotNull(symbols, note).takeIf { it.isNotEmpty() }?.let { { Text(it.joinToString("\n")) } },
    )
}

private fun said(error: AppError) =
    when (error) {
        AppError.ModelMissing -> R.string.read_no_model
        AppError.OutOfMemory -> R.string.read_no_memory
        else -> R.string.read_failed
    }
