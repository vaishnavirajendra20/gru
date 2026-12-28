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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.AppError
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.SourceLink
import com.gru.app.core.model.StudyAction
import com.gru.app.core.retrieval.AnswerCitation
import com.gru.app.core.retrieval.Counting
import com.gru.app.core.retrieval.GroundedResult
import com.gru.app.core.retrieval.IndexStatus
import com.gru.app.core.safety.safetyMessage
import com.gru.app.ui.common.GruButton
import com.gru.app.ui.common.GruOutlinedButton
import com.gru.app.ui.common.MathText

private val MAKES = setOf(StudyAction.TEST, StudyAction.VISUALIZE, StudyAction.PRACTICE_QUESTION)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatPanel(
    viewModel: ReaderViewModel,
    onOpenModels: () -> Unit,
    modifier: Modifier = Modifier,
    onShown: () -> Unit,
) {
    val turns by viewModel.chat.turns.collectAsStateWithLifecycle()
    val allFiles by viewModel.allFiles.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
    val last = turns.lastOrNull()
    // Follow the newest text as it arrives.
    LaunchedEffect(turns.size, last?.result) { scroll.animateScrollTo(scroll.maxValue) }
    Column(modifier = modifier.imePadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        // Everything above the question scrolls, so that a half-height sheet still has room for it.
        Column(modifier = Modifier.weight(1f).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column {
                Notices(viewModel, onOpenModels)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!allFiles, { viewModel.useAllFiles(false) }, { Text(stringResource(R.string.chat_this_file)) })
                    FilterChip(allFiles, { viewModel.useAllFiles(true) }, { Text(stringResource(R.string.chat_chosen_files)) })
                    ModeChooser(viewModel.teaching)
                    LevelChooser(viewModel.teaching)
                }
            }
            ReadPage(viewModel)
            if (turns.isEmpty()) Text(stringResource(R.string.chat_empty))
            turns.forEach { turn ->
                Turn(turn, viewModel.notes::offer, viewModel::answerAgain.takeIf { turn === last }) { hit ->
                    if (viewModel.show(hit)) onShown()
                }
            }
            // Hints belong to a problem being solved, not to questions or a diagram made from a selection.
            (last?.result as? GroundedResult.Guided)
                ?.takeUnless { last.action in MAKES }
                ?.let { HelpButtons(viewModel.chat, last.question, it) }
        }
        Composer(viewModel.chat, last, viewModel.voice::heard)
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
            GruButton(onClick = viewModel::loadModel) { Text(stringResource(R.string.chat_load)) }
        }

        ModelNote.NOT_INSTALLED, ModelNote.FAILED -> {
            val text = if (model == ModelNote.FAILED) R.string.chat_model_failed else R.string.chat_model_missing
            Note(stringResource(text))
            GruButton(onClick = onOpenModels) { Text(stringResource(R.string.chat_models)) }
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
    onSave: (Saving) -> Unit,
    /** Null for all but the last turn. */
    onAgain: ((deeper: Boolean) -> Unit)?,
    onShow: (SearchHit) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.chat_you), style = MaterialTheme.typography.labelMedium)
        turn.about?.let { Text(stringResource(R.string.chat_about, it), style = MaterialTheme.typography.bodySmall, maxLines = 2) }
        if (turn.cut) Text(stringResource(R.string.chat_cut), style = MaterialTheme.typography.bodySmall)
        val action = turn.action?.let { stringResource(it.label) }
        Text(action ?: turn.question)
        Asked(turn)
        Column(
            modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            when {
                turn.unavailable -> Text(stringResource(R.string.chat_not_built, action.orEmpty()))
                turn.stopped -> Text(stringResource(R.string.chat_stopped), style = MaterialTheme.typography.labelLarge)
                turn.result == null -> Working()
                else -> Result(turn.result, turn.action, onShow)
            }
            val answered = turn.result as? GroundedResult.Answered
            if (answered != null && onAgain != null) Again(onAgain)
            val source =
                answered
                    ?.citations
                    ?.firstOrNull()
                    ?.hit
                    ?.chunk
            if (answered != null && source != null) {
                TextButton(onClick = { onSave(Saving(BlockKind.AI, answered.text, SourceLink(source.documentId, source.page))) }) {
                    Text(stringResource(R.string.save_to_notebook))
                }
            }
        }
    }
}

/** What was pressed for more help, and what was typed with it. */
@Composable
private fun Asked(turn: ChatTurn) {
    turn.help?.let { Text(stringResource(helpLabel(it)), style = MaterialTheme.typography.labelMedium) }
    turn.tried?.let { Text(it) }
}

/** Nothing the model writes is shown before it has been checked: text that is then withdrawn misleads (D-044). */
@Composable
private fun Working() {
    Text(stringResource(R.string.chat_thinking), style = MaterialTheme.typography.labelLarge)
    LinearProgressIndicator(Modifier.fillMaxWidth())
}

@Composable
private fun Result(
    result: GroundedResult,
    action: StudyAction?,
    onShow: (SearchHit) -> Unit,
) {
    when (result) {
        is GroundedResult.Answered -> {
            Explanation(result, action, onShow)
        }

        is GroundedResult.Calculated -> {
            Calculated(result)
        }

        is GroundedResult.Guided -> {
            Guided(result, onShow)
        }

        is GroundedResult.Diagnosed -> {
            Diagnosed(result, onShow)
        }

        is GroundedResult.Disagreement -> {
            Text(stringResource(R.string.chat_disagree))
            Quotes(listOf(result.first, result.second), onShow)
            Searched(result.passages, onShow)
        }

        is GroundedResult.NotInFiles -> {
            Text(stringResource(if (result.byModel) R.string.chat_not_found else R.string.chat_no_match))
            Searched(result.passages, onShow)
        }

        is GroundedResult.Unverified -> {
            Text(stringResource(R.string.chat_unverified))
            Searched(result.passages, onShow)
        }

        is GroundedResult.Failed -> {
            Text(stringResource(messageFor(result.error)), color = MaterialTheme.colorScheme.error)
        }

        is GroundedResult.Counted, is GroundedResult.Remembered, is GroundedResult.Safety, GroundedResult.NoHistory -> {
            Noted(result)
        }
    }
}

/** The application's own short replies: nothing to cite. */
@Composable
private fun Noted(result: GroundedResult) {
    when (result) {
        is GroundedResult.Counted -> {
            val text = if (result.what == Counting.PAGES) R.plurals.chat_pages else R.plurals.chat_files
            Text(pluralStringResource(text, result.number, result.number))
        }

        is GroundedResult.Remembered -> {
            Text(stringResource(R.string.chat_remembered, result.what.joinToString("; ")))
        }

        is GroundedResult.Safety -> {
            Text(stringResource(safetyMessage(result.kind)))
        }

        GroundedResult.NoHistory -> {
            Text(stringResource(R.string.chat_no_history))
        }

        else -> {}
    }
}

/** The model's words, apart from the file's, which are quoted under them. */
@Composable
private fun Explanation(
    result: GroundedResult.Answered,
    action: StudyAction?,
    onShow: (SearchHit) -> Unit,
) {
    val heading =
        when {
            result.literal -> R.string.chat_literal
            action == StudyAction.SHORTEN -> R.string.chat_ai_shortened
            action == StudyAction.EXPAND -> R.string.chat_ai_added
            else -> R.string.chat_explanation
        }
    Text(stringResource(heading), style = MaterialTheme.typography.labelMedium)
    if (action == StudyAction.SHORTEN) {
        Shortened(result.text)
    } else {
        MathText(result.text)
    }
    LocalSpeaker.current(result.text, false)
    if (hasNumbers(result.text)) NotChecked()
    if (result.partial) Text(stringResource(R.string.chat_partial), style = MaterialTheme.typography.bodySmall)
    Quotes(result.citations, onShow)
    Searched(result.passages, onShow)
    if (result.check) Text(stringResource(R.string.chat_check))
    Why(result.why)
}

/** The file and page a passage is on: an answer may come from several files. */
@Composable
private fun place(hit: SearchHit): String =
    stringResource(R.string.chat_place, hit.documentTitle, stringResource(R.string.reader_page, hit.chunk.page))

/** The file's own words, apart from what the model wrote (plan T3.9.1); a chip opens the page and marks them. */
@Composable
internal fun Quotes(
    citations: List<AnswerCitation>,
    onShow: (SearchHit) -> Unit,
) {
    citations.forEach { citation ->
        val hit = citation.hit
        Text(stringResource(R.string.chat_quote, citation.quote), style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
        val label = stringResource(R.string.chat_citation, citation.id, place(hit))
        AssistChip(onClick = { onShow(hit.copy(chunk = hit.chunk.copy(text = citation.quote))) }, label = { Text(label) })
    }
}

/** The passages that were searched, for the student to inspect (plan T3.9.4). */
@Composable
private fun Searched(
    passages: List<SearchHit>,
    onShow: (SearchHit) -> Unit,
) {
    if (passages.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { open = !open }) {
        Text(stringResource(if (open) R.string.chat_hide_passages else R.string.chat_show_passages, passages.size))
    }
    if (!open) return
    passages.forEach { hit ->
        Text(hit.chunk.text, style = MaterialTheme.typography.bodySmall)
        AssistChip(onClick = { onShow(hit) }, label = { Text(place(hit)) })
    }
}

/** The selected words, or else the page in view, read aloud (plan T9.9.3). */
@Composable
private fun ReadPage(viewModel: ReaderViewModel) {
    val selection by viewModel.selection.state.collectAsStateWithLifecycle()
    val words by produceState("", viewModel.place.current.page, selection?.text) { value = viewModel.voice.reading() }
    LocalSpeaker.current(words, true)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Composer(
    chat: ReaderChat,
    last: ChatTurn?,
    onSaid: (String) -> Unit,
) {
    val about by chat.about.collectAsStateWithLifecycle()
    val wanted by chat.wantsQuestion.collectAsStateWithLifecycle()
    val field = remember { FocusRequester() }
    LaunchedEffect(wanted) {
        if (wanted) {
            field.requestFocus()
            chat.wantQuestion(false)
        }
    }
    about?.let { words ->
        InputChip(
            selected = true,
            onClick = chat::detach,
            label = { Text(stringResource(R.string.chat_about, words), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingIcon = { Text(stringResource(R.string.chat_about_remove)) },
        )
    }
    OutlinedTextField(
        value = chat.draft,
        onValueChange = { chat.draft = it },
        label = { Text(stringResource(R.string.chat_question)) },
        modifier = Modifier.fillMaxWidth().focusRequester(field),
        maxLines = 4,
    )
    LocalMic.current(onSaid)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (last?.running == true) {
            GruButton(onClick = chat::stop) { Text(stringResource(R.string.chat_stop)) }
        } else {
            GruButton(
                onClick = {
                    chat.ask(chat.draft)
                    chat.draft = ""
                },
                enabled = chat.draft.isNotBlank(),
            ) { Text(stringResource(R.string.chat_send)) }
            if (last != null && (last.stopped || last.result is GroundedResult.Failed)) {
                GruOutlinedButton(onClick = chat::retry) { Text(stringResource(R.string.chat_retry)) }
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
