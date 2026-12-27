package com.gru.app.feature.notebook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.LibraryStore
import com.gru.app.core.database.NotebookStore
import com.gru.app.core.handwriting.HandwritingRecords
import com.gru.app.core.handwriting.Working
import com.gru.app.core.handwriting.asProblem
import com.gru.app.core.handwriting.asWritten
import com.gru.app.core.handwriting.typed
import com.gru.app.core.handwriting.working
import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.HelpMove
import com.gru.app.core.model.Interpretation
import com.gru.app.core.model.PageBox
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.model.SourceRef
import com.gru.app.core.model.StudyAction
import com.gru.app.core.model.included
import com.gru.app.core.retrieval.GroundedResult
import com.gru.app.core.teaching.ActionContext
import com.gru.app.core.teaching.ActionDispatcher
import com.gru.app.core.teaching.ActionEvent
import com.gru.app.core.teaching.OWN_WRITING
import com.gru.app.core.teaching.TeachingSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** What came of an action on handwriting; the app's words, kept apart from the student's. */
data class Answer(
    val action: StudyAction,
    val result: GroundedResult,
    /** The written line it is about, to mark on the sheet. */
    val at: PageBox? = null,
    /** Lines, counted from 1, that could not be checked. */
    val skipped: List<Int> = emptyList(),
)

data class AnalysisState(
    val busy: Boolean = false,
    val answer: Answer? = null,
)

/** Runs what the student chose on confirmed writing (plan Parts 8.8 and 8.9). Nothing here starts by itself. */
@HiltViewModel
class AnalysisViewModel
    @Inject
    constructor(
        private val dispatcher: ActionDispatcher,
        private val records: HandwritingRecords,
        private val notebooks: NotebookStore,
        private val documents: DocumentStore,
        private val library: LibraryStore,
        private val teaching: TeachingSettings,
        private val ids: IdGenerator,
    ) : ViewModel() {
        private val state = MutableStateFlow(AnalysisState())
        val shown: StateFlow<AnalysisState> = state.asStateFlow()
        private var work: Job? = null

        private var shownFor: List<ReadDrawing>? = null

        /** Drops an answer that was made about other writing. */
        fun showing(drawings: List<ReadDrawing>) {
            if (shownFor != null && shownFor != drawings) {
                work?.cancel()
                state.value = AnalysisState()
            }
            shownFor = drawings
        }

        /** [drawings] have been confirmed. [problem] is what was being solved; empty means the first line says it. */
        fun run(
            action: StudyAction,
            drawings: List<ReadDrawing>,
            problem: String,
        ) {
            val first = drawings.firstOrNull() ?: return
            work?.cancel()
            work =
                viewModelScope.launch {
                    state.value = AnalysisState(busy = true)
                    val words = drawings.joinToString("\n") { it.reading.text }
                    val checking = action == StudyAction.CHECK_WORK
                    val stated = problem.trim().ifEmpty { null }
                    val steps = if (checking) working(first.reading, if (stated == null) 0 else null) else null
                    var request = request(action, first, words)
                    if (steps != null) {
                        val line =
                            stated ?: first.reading.lines
                                .firstOrNull()
                                ?.let { typed(it, first.reading.kind) }
                                .orEmpty()
                        request =
                            request.copy(
                                action = StudyAction.ASK,
                                question = asProblem(line),
                                help = HelpMove.CHECK,
                                tried = steps.steps.joinToString("\n"),
                            )
                    }
                    val context = ActionContext(request.copy(teachingMode = teaching.mode.value.id), scope())
                    dispatcher.dispatch(context).collect { event ->
                        val result =
                            when (event) {
                                is ActionEvent.Done -> event.result
                                is ActionEvent.NotAvailable -> GroundedResult.NotInFiles(byModel = false, emptyList())
                                is ActionEvent.Progress -> return@collect
                            }
                        val answer = answer(action, result, first, steps)
                        state.value = AnalysisState(answer = answer)
                        keep(first, action, answer.result)
                    }
                }
        }

        fun cancel() {
            work?.cancel()
            state.update { it.copy(busy = false) }
        }

        private fun answer(
            action: StudyAction,
            result: GroundedResult,
            drawing: ReadDrawing,
            steps: Working?,
        ): Answer {
            val wrong = (result as? GroundedResult.Diagnosed)?.finding?.let { steps?.line(it.location) }
            val at = wrong?.let { drawing.reading.lines[it].box }
            val shown =
                if (wrong != null) {
                    result.copy(finding = result.finding?.let { it.copy(evidence = asWritten(it.evidence, wrong)) })
                } else {
                    result
                }
            return Answer(action, shown, at, steps?.skipped.orEmpty().map { it + 1 })
        }

        private suspend fun request(
            action: StudyAction,
            drawing: ReadDrawing,
            words: String,
        ): ActionRequest {
            val notebook = drawing.key.notebookId
            val title =
                notebooks
                    .notebooks()
                    .first()
                    .firstOrNull { it.id == notebook }
                    ?.name
                    .orEmpty()
            return ActionRequest(
                action,
                SourceRef(notebook, title, maxOf(drawing.page, 1), emptyList()),
                words,
                surrounding = "",
                preferences = mapOf(OWN_WRITING to "true"),
            )
        }

        private suspend fun scope() = RetrievalScope(included(documents.documents(), library.filings().first(), library.folders().first()))

        private suspend fun keep(
            drawing: ReadDrawing,
            action: StudyAction,
            result: GroundedResult,
        ) {
            val said = plain(result).ifBlank { return }
            val made = Interpretation(ids.newId(), drawing.reading.id, action, said, System.currentTimeMillis())
            withContext(Dispatchers.IO) { records.add(drawing.key, made) }
        }
    }
