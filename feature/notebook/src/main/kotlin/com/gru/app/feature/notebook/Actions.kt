package com.gru.app.feature.notebook

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.StudyAction
import com.gru.app.core.retrieval.GroundedResult
import com.gru.app.core.safety.safetyMessage
import kotlinx.coroutines.launch

private val OFFERED =
    listOf(
        StudyAction.EXPLAIN to R.string.act_explain,
        StudyAction.CHECK_WORK to R.string.act_check,
        StudyAction.SUMMARIZE to R.string.act_summarize,
        StudyAction.PRACTICE_QUESTION to R.string.act_practice,
    )

/** What can be done with confirmed writing (plan T8.6.2), and the answer, set apart as the app's words. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Actions(
    drawing: Drawing,
    read: ReadingState,
    viewModel: AnalysisViewModel = hiltViewModel(),
) {
    val state by viewModel.shown.collectAsStateWithLifecycle()
    var problem by rememberSaveable { mutableStateOf("") }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(read.drawings) { viewModel.showing(read.drawings) }
    LaunchedEffect(state.answer) { drawing.highlight = state.answer?.at }
    OutlinedTextField(
        problem,
        { problem = it },
        Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.act_problem)) },
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OFFERED.forEach { (action, name) ->
            OutlinedButton(onClick = { viewModel.run(action, read.drawings, problem) }, enabled = !state.busy) {
                Text(stringResource(name))
            }
        }
        TextButton(
            onClick = {
                val text = read.drawings.joinToString("\n") { it.reading.text }
                scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("", text))) }
            },
        ) {
            Text(stringResource(R.string.act_copy))
        }
    }
    if (state.busy) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        TextButton(onClick = viewModel::cancel) { Text(stringResource(R.string.read_cancel)) }
    }
    state.answer?.let { Answered(it) }
}

@Composable
private fun Answered(answer: Answer) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.act_app_says), style = MaterialTheme.typography.labelMedium)
            val result = answer.result
            Text(
                plain(result).ifBlank {
                    if (result is GroundedResult.Safety) {
                        stringResource(safetyMessage(result.kind))
                    } else {
                        stringResource(nothing(result))
                    }
                },
            )
            if (answer.at != null) Text(stringResource(R.string.act_marked), style = MaterialTheme.typography.labelMedium)
            if (answer.skipped.isNotEmpty()) {
                Text(stringResource(R.string.act_skipped, answer.skipped.joinToString()))
            }
        }
    }
}

private fun nothing(result: GroundedResult) =
    when (result) {
        is GroundedResult.NotInFiles -> R.string.act_not_in_files
        is GroundedResult.Unverified -> R.string.act_unverified
        is GroundedResult.Disagreement -> R.string.act_disagree
        is GroundedResult.Failed -> R.string.act_failed
        else -> R.string.act_nothing
    }
