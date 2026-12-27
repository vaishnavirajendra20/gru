package com.gru.app.di

import com.gru.app.core.model.DiagramType
import com.gru.app.core.retrieval.GroundedResult
import com.gru.app.core.teaching.ActionContext
import com.gru.app.core.teaching.ActionEvent
import com.gru.app.core.teaching.ActionHandler
import com.gru.app.feature.diagram.DiagramMaker
import com.gru.app.feature.diagram.Wanted
import kotlinx.coroutines.flow.flow

/** What is tried, in this order, on the page the words are on. */
private val TRIED = listOf(DiagramType.CONCEPT_MAP, DiagramType.FLOWCHART, DiagramType.CAUSE_EFFECT, DiagramType.MIND_MAP)

/** "Visualize" on selected words: a diagram of their page, saved where the other diagrams are. */
class PageDiagramHandler(
    private val maker: DiagramMaker,
) : ActionHandler {
    override fun handle(context: ActionContext) =
        flow {
            val source = context.request.source
            val made =
                TRIED.firstNotNullOfOrNull { type ->
                    maker.make(Wanted(source.documentId, type, source.page, source.page))
                }
            val text =
                if (made == null) {
                    "There is not enough on page ${source.page} to draw a diagram from."
                } else {
                    "I drew a diagram of page ${source.page}. Open Diagrams from Home to see it."
                }
            emit(ActionEvent.Done(GroundedResult.Guided(text, 0)))
        }
}
