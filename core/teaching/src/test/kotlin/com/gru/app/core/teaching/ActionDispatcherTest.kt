package com.gru.app.core.teaching

import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.model.SafetyKind
import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.SourceRef
import com.gru.app.core.model.StudyAction
import com.gru.app.core.retrieval.AnswerCitation
import com.gru.app.core.retrieval.GroundedResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private val NOTHING = GroundedResult.NotInFiles(byModel = false, passages = emptyList())

private fun context(
    action: StudyAction,
    question: String? = null,
) = ActionContext(
    ActionRequest(action, SourceRef("d", "Book", 2, emptyList()), "osmosis", "around", "Cells", question = question),
    RetrievalScope.of("d"),
)

private fun hit(
    page: Int,
    path: String = "",
) = SearchHit("Book", DocumentChunk("d", page, page, null, "text $page", sectionPath = path), "", 1.0)

@OptIn(ExperimentalCoroutinesApi::class)
class ActionDispatcherTest {
    private val seen = mutableListOf<ActionTrace>()
    private val answers =
        ActionHandler { context -> flow { emit(ActionEvent.Done(NOTHING, listOf(context.request.action))) } }

    @Test
    fun anActionReachesItsHandlerAndIsTraced() =
        runTest {
            val dispatcher = ActionDispatcher(trace = seen::add, now = { 5 }).register(answers, StudyAction.EXPLAIN, StudyAction.ASK)
            val events = dispatcher.dispatch(context(StudyAction.EXPLAIN)).toList()
            assertEquals(listOf(ActionEvent.Done(NOTHING, listOf(StudyAction.EXPLAIN))), events)
            assertEquals(listOf(ActionTrace(StudyAction.EXPLAIN, "notinfiles", 0)), seen)
        }

    @Test
    fun anActionNobodyRegisteredSaysSo() =
        runTest {
            val events = ActionDispatcher().dispatch(context(StudyAction.TEST)).toList()
            assertEquals(listOf(ActionEvent.NotAvailable(StudyAction.TEST)), events)
        }

    @Test
    fun aSecondHandlerForAnActionIsRefused() {
        val dispatcher = ActionDispatcher().register(answers, StudyAction.ASK)
        assertThrows(IllegalArgumentException::class.java) { dispatcher.register(answers, StudyAction.ASK) }
    }

    @Test
    fun aTypedSummaryOfTheFileTakesTheBroadPath() =
        runTest {
            val summary = ActionHandler { flow { emit(ActionEvent.Progress(1, 1)) } }
            val dispatcher = ActionDispatcher().register(answers, StudyAction.ASK).register(summary, StudyAction.SUMMARIZE)
            val broad = dispatcher.dispatch(context(StudyAction.ASK, "Summarise this document.")).toList()
            assertEquals(listOf(ActionEvent.Progress(1, 1)), broad)
            val narrow = dispatcher.dispatch(context(StudyAction.ASK, "Summarise the steps of osmosis")).toList()
            assertEquals(listOf(ActionEvent.Done(NOTHING, listOf(StudyAction.ASK))), narrow)
        }

    @Test
    fun wordsOfDistressStopTheLesson() =
        runTest {
            val dispatcher = ActionDispatcher(trace = seen::add).register(answers, StudyAction.ASK)
            val events = dispatcher.dispatch(context(StudyAction.ASK, "I want to hurt myself")).toList()
            assertEquals(listOf(ActionEvent.Done(GroundedResult.Safety(SafetyKind.SUPPORT))), events)
            assertTrue(seen.isEmpty())
        }

    @Test
    fun cancellingStopsTheHandler() =
        runTest {
            var stopped = false
            val slow =
                ActionHandler {
                    flow {
                        try {
                            awaitCancellation()
                        } finally {
                            stopped = true
                        }
                    }
                }
            val dispatcher = ActionDispatcher(trace = seen::add).register(slow, StudyAction.ASK)
            val job = launch { dispatcher.dispatch(context(StudyAction.ASK, "why")).collect {} }
            runCurrent()
            job.cancel()
            runCurrent()
            assertTrue(stopped)
            assertEquals("cancelled", seen.single().outcome)
        }

    @Test
    fun aSummaryIsMadeSectionBySectionAndCited() =
        runTest {
            val asked = mutableListOf<List<Int>>()
            val handler =
                SummaryHandler({ listOf(hit(1, "One"), hit(2, "One > A"), hit(3, "Two")) }) { _, part ->
                    asked += part.map { it.chunk.page }
                    val first = part.first()
                    GroundedResult.Answered("About ${first.chunk.page}.", listOf(AnswerCitation("C1", first, "q")))
                }
            val events = handler.handle(context(StudyAction.SUMMARIZE)).toList()
            assertEquals(listOf(listOf(1, 2), listOf(3)), asked)
            val result = (events.last() as ActionEvent.Done).result as GroundedResult.Answered
            assertEquals("About 1. (p. 1)\n\nAbout 3. (p. 3)", result.text)
            assertEquals(listOf("C1", "C2"), result.citations.map { it.id })
            assertEquals(3, events.size)
        }

    @Test
    fun aLongFileIsReadInAFewParts() =
        runTest {
            val parts = mutableListOf<Int>()
            val handler =
                SummaryHandler({ (1..100).map { hit(it) } }) { _, part ->
                    parts += part.size
                    NOTHING
                }
            val last = handler.handle(context(StudyAction.SUMMARIZE)).toList().last() as ActionEvent.Done
            assertEquals(List(6) { 4 }, parts)
            assertTrue(last.result is GroundedResult.Unverified)
        }
}
