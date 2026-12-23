package com.gru.app.feature.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.AppError
import com.gru.app.core.model.SearchHit
import com.gru.app.core.retrieval.Counting
import com.gru.app.core.retrieval.GroundedResult
import com.gru.app.core.retrieval.IndexStatus

@Composable
internal fun ChatPanel(
    viewModel: ReaderViewModel,
    onOpenModels: () -> Unit,
    modifier: Modifier = Modifier,
    onShown: () -> Unit,
) {
    val turns by viewModel.chat.turns.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
    val last = turns.lastOrNull()
    // Follow the newest text as it arrives.
    LaunchedEffect(turns.size, last?.draft?.length, last?.result) { scroll.animateScrollTo(scroll.maxValue) }
    Column(modifier = modifier.imePadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Notices(viewModel, onOpenModels)
        Column(modifier = Modifier.weight(1f).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (turns.isEmpty()) Text(stringResource(R.string.chat_empty))
            turns.forEach { turn ->
                Turn(turn) { hit ->
                    viewModel.show(hit)
                    onShown()
                }
            }
        }
        Composer(viewModel.chat, last)
    }
}

/** Indexing and model states, shown only while they matter. */
@Composable
private fun Notices(
    viewModel: ReaderViewModel,
    onOpenModels: () -> Unit,
) {
    val index by viewModel.index.collectAsStateWithLifecycle()
    val model by viewModel.model.collectAsStateWithLifecycle()
    when (val status = index) {
        is IndexStatus.Working -> {
            Note(stringResource(R.string.chat_indexing, status.done, status.total))
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        is IndexStatus.Paused -> {
            Note(stringResource(R.string.chat_index_paused, status.done, status.total))
        }

        is IndexStatus.Unavailable -> {
            Note(stringResource(R.string.chat_keyword_only))
        }

        IndexStatus.Ready, IndexStatus.Unknown -> {}
    }
    when (model) {
        ModelNote.NONE -> {}

        ModelNote.LOADING -> {
            Note(stringResource(R.string.chat_model_loading))
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        ModelNote.NOT_LOADED -> {
            Note(stringResource(R.string.chat_model_not_loaded))
            Button(onClick = viewModel::loadModel) { Text(stringResource(R.string.chat_load)) }
        }

        ModelNote.NOT_INSTALLED, ModelNote.FAILED -> {
            val text = if (model == ModelNote.FAILED) R.string.chat_model_failed else R.string.chat_model_missing
            Note(stringResource(text))
            Button(onClick = onOpenModels) { Text(stringResource(R.string.chat_models)) }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
private fun Turn(
    turn: ChatTurn,
    onShow: (SearchHit) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.chat_you), style = MaterialTheme.typography.labelMedium)
        Text(turn.question)
        Column(
            modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            when {
                turn.stopped -> Text(stringResource(R.string.chat_stopped), style = MaterialTheme.typography.labelLarge)
                turn.result == null -> Draft(turn.draft)
                else -> Result(turn.result, onShow)
            }
        }
    }
}

@Composable
private fun Draft(draft: String) {
    if (draft.isEmpty()) {
        Text(stringResource(R.string.chat_thinking), style = MaterialTheme.typography.labelLarge)
    } else {
        Text(stringResource(R.string.chat_draft), style = MaterialTheme.typography.labelLarge)
        Text(draft, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    LinearProgressIndicator(Modifier.fillMaxWidth())
}

@Composable
private fun Result(
    result: GroundedResult,
    onShow: (SearchHit) -> Unit,
) {
    when (result) {
        is GroundedResult.Answered -> {
            Text(stringResource(R.string.chat_from_file), style = MaterialTheme.typography.labelMedium)
            SelectionContainer { Text(result.text) }
            Citations(result.citations.map { it.id to it.hit }, onShow)
        }

        is GroundedResult.NotInFiles -> {
            Text(stringResource(R.string.chat_not_found))
            Related(result.passages, onShow)
        }

        is GroundedResult.Unverified -> {
            Text(stringResource(R.string.chat_unverified))
            Related(result.passages, onShow)
        }

        is GroundedResult.Failed -> {
            Text(stringResource(messageFor(result.error)), color = MaterialTheme.colorScheme.error)
        }

        is GroundedResult.Counted -> {
            val text = if (result.what == Counting.PAGES) R.plurals.chat_pages else R.plurals.chat_files
            Text(pluralStringResource(text, result.number, result.number))
        }

        GroundedResult.NoHistory -> {
            Text(stringResource(R.string.chat_no_history))
        }
    }
}

/** What was searched, offered for the student to read; these do not support any answer. */
@Composable
private fun Related(
    passages: List<SearchHit>,
    onShow: (SearchHit) -> Unit,
) {
    if (passages.isEmpty()) return
    Text(stringResource(R.string.chat_closest), style = MaterialTheme.typography.labelMedium)
    Citations(passages.distinctBy { it.chunk.page }.map { null to it }, onShow)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Citations(
    citations: List<Pair<String?, SearchHit>>,
    onShow: (SearchHit) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        citations.forEach { (id, hit) ->
            val page = stringResource(R.string.reader_page, hit.chunk.page)
            // The id matches the [C1] written in the answer.
            val label = if (id == null) page else stringResource(R.string.chat_citation, id, page)
            AssistChip(onClick = { onShow(hit) }, label = { Text(label) })
        }
    }
}

@Composable
private fun Composer(
    chat: ReaderChat,
    last: ChatTurn?,
) {
    var question by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(
        value = question,
        onValueChange = { question = it },
        label = { Text(stringResource(R.string.chat_question)) },
        modifier = Modifier.fillMaxWidth(),
        maxLines = 4,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (last?.running == true) {
            Button(onClick = chat::stop) { Text(stringResource(R.string.chat_stop)) }
        } else {
            Button(
                onClick = {
                    chat.ask(question)
                    question = ""
                },
                enabled = question.isNotBlank(),
            ) { Text(stringResource(R.string.chat_send)) }
            if (last != null && (last.stopped || last.result is GroundedResult.Failed)) {
                OutlinedButton(onClick = chat::retry) { Text(stringResource(R.string.chat_retry)) }
            } else if (last?.result is GroundedResult.Unverified) {
                TextButton(onClick = chat::retry) { Text(stringResource(R.string.chat_retry)) }
            }
        }
    }
}

@StringRes
private fun messageFor(error: AppError): Int =
    when (error) {
        AppError.ModelMissing -> R.string.chat_error_no_model
        AppError.PromptTooLong -> R.string.chat_error_long
        AppError.OutOfMemory -> R.string.chat_error_memory
        else -> R.string.chat_error_other
    }
