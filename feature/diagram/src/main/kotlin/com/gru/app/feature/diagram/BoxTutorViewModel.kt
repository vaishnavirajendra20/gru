package com.gru.app.feature.diagram

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.model.SourceRef
import com.gru.app.core.model.StudyAction
import com.gru.app.core.retrieval.GroundedResult
import com.gru.app.core.teaching.ActionContext
import com.gru.app.core.teaching.ActionDispatcher
import com.gru.app.core.teaching.result
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** An answer about a box: [text] is null while it is being made, and empty when none could be given. */
data class BoxAnswer(
    val node: String,
    val text: String? = null,
    val pages: List<Int> = emptyList(),
)

/** Asks the tutor about a box, with what the diagram says around it (plan T9.6.1, T9.6.3). */
@HiltViewModel
class BoxTutorViewModel
    @Inject
    constructor(
        private val dispatcher: ActionDispatcher,
        private val documents: DocumentStore,
    ) : ViewModel() {
        private val current = MutableStateFlow<BoxAnswer?>(null)
        val answer: StateFlow<BoxAnswer?> = current.asStateFlow()
        private var job: Job? = null

        /** [question] null asks for an explanation of the box itself. */
        fun ask(
            node: String,
            label: String,
            around: String,
            documentId: String?,
            page: Int,
            question: String?,
        ) {
            stop()
            current.value = BoxAnswer(node)
            job =
                viewModelScope.launch {
                    val title =
                        documents
                            .documents()
                            .find { it.id == documentId }
                            ?.title
                            .orEmpty()
                    val source = SourceRef(documentId.orEmpty(), title, page, emptyList())
                    val action = if (question == null) StudyAction.EXPLAIN else StudyAction.ASK
                    val request = ActionRequest(action, source, label, around, question = question)
                    val result = dispatcher.result(ActionContext(request, RetrievalScope.of(documentId)))
                    current.value = shown(node, result)
                }
        }

        fun stop() {
            job?.cancel()
            current.value = null
        }

        private fun shown(
            node: String,
            result: GroundedResult,
        ): BoxAnswer =
            when (result) {
                is GroundedResult.Answered -> {
                    BoxAnswer(node, result.text, result.citations.map { it.hit.chunk.page }.distinct())
                }

                is GroundedResult.Guided -> {
                    BoxAnswer(node, result.text, result.citations.map { it.hit.chunk.page }.distinct())
                }

                is GroundedResult.Calculated -> {
                    BoxAnswer(node, "${result.answer}\n${result.reading}")
                }

                else -> {
                    BoxAnswer(node, "")
                }
            }
    }
