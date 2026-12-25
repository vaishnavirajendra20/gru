package com.gru.app.core.teaching

import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.SourceRef
import com.gru.app.core.retrieval.GroundedResult
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/** Set in a request's preferences when its words are the student's own writing and not a file's. */
const val OWN_WRITING = "own_writing"

private const val ASKED = "What does this say? Give the main points in one or two sentences."

/** The student's own words as a passage, so that they are answered from and cited like any other. */
fun ownPassage(
    source: SourceRef,
    words: String,
) = SearchHit(source.documentTitle, DocumentChunk(source.documentId, source.page, 0, null, words), words, 1.0)

/** Summarises the student's own writing; every other request goes to [files]. */
class OwnWordsHandler(
    private val files: ActionHandler,
    private val over: suspend (question: String, List<SearchHit>) -> GroundedResult,
) : ActionHandler {
    override fun handle(context: ActionContext) =
        flow {
            val request = context.request
            if (OWN_WRITING in request.preferences) {
                val passage = ownPassage(request.source, request.text.take(MOST_WORDS * WORD))
                emit(ActionEvent.Done(over(ASKED, listOf(passage))))
            } else {
                emitAll(files.handle(context))
            }
        }

    private companion object {
        /** Characters a word takes, so that the passage stays one the model has room for. */
        const val WORD = 6
    }
}
