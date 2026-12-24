package com.gru.app.feature.reader

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.DocumentSection
import com.gru.app.core.model.HeadingSource
import com.gru.app.core.model.PageBox
import com.gru.app.core.model.SourceRef
import com.gru.app.core.model.StudyAction
import com.gru.app.core.retrieval.GroundedResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderActionsTest {
    private val source = SourceRef("doc", "Book", 5, listOf(2), 3..9, listOf(PageBox(0.1f, 0.2f, 0.3f, 0.22f)))
    private val selection = Selection("mitosis", source, surrounding = "Cells divide by mitosis.")
    private val sections = listOf(section("Cells", 1), section("Division", 4), section("Genes", 9))
    private val sent = mutableListOf<ChatTurn>()

    private fun section(
        title: String,
        page: Int,
    ) = DocumentSection(page, null, 1, title, page, page, HeadingSource.entries.first())

    private fun TestScope.chat() =
        ReaderChat(backgroundScope) {
            sent += it
            GroundedResult.NoHistory
        }

    private fun request(
        action: StudyAction,
        words: Selection = selection,
    ) = actionRequest(action, words, sections)

    @Test
    fun everyActionCarriesTheWordsAndWhereTheyAre() {
        StudyAction.entries.forEach { action ->
            val expected = ActionRequest(action, source, "mitosis", "Cells divide by mitosis.", section = "Division")
            assertEquals(expected, request(action))
        }
        assertNull(actionRequest(StudyAction.EXPLAIN, selection, emptyList()).section)
    }

    @Test
    fun explainExpandAndShortenAskTheChatAboutTheWords() =
        runTest {
            val chat = chat()
            val dispatcher = ChatDispatcher(chat)
            val actions = listOf(StudyAction.EXPLAIN, StudyAction.EXPAND, StudyAction.SHORTEN)
            actions.forEach {
                dispatcher.dispatch(request(it))
                runCurrent()
            }
            assertEquals(actions, sent.map { it.action })
            assertEquals(listOf("mitosis", "mitosis", "mitosis"), sent.map { it.about })
            assertEquals(3, sent.map { it.question }.distinct().size)
        }

    @Test
    fun askWaitsForTheQuestionWithTheWordsAttached() =
        runTest {
            val chat = chat()
            ChatDispatcher(chat).dispatch(request(StudyAction.ASK))
            runCurrent()
            assertEquals("mitosis", chat.about.value)
            assertTrue(chat.wantsQuestion.value)
            assertTrue(sent.isEmpty())
        }

    @Test
    fun testsAndDiagramsSayTheyAreNotBuiltAndAskNoModel() =
        runTest {
            val chat = chat()
            ChatDispatcher(chat).dispatch(request(StudyAction.TEST))
            ChatDispatcher(chat).dispatch(request(StudyAction.VISUALIZE))
            runCurrent()
            chat.retry()
            runCurrent()
            assertTrue(chat.turns.value.all { it.unavailable && !it.running })
            assertTrue(sent.isEmpty())
        }

    @Test
    fun anActionStopsTheReplyBeingMadeAndSaysWhenItCutTheWords() =
        runTest {
            val chat = ReaderChat(backgroundScope) { awaitCancellation() }
            chat.ask("Slow question")
            runCurrent()
            ChatDispatcher(chat).dispatch(request(StudyAction.EXPLAIN, selection.copy(text = "word ".repeat(100))))
            runCurrent()
            val (first, second) = chat.turns.value
            assertTrue(first.stopped)
            assertTrue(second.running && second.cut)
            assertFalse(first.cut)
        }

    @Test
    fun theBarGoesAboveTheWordsElseBelowAndStaysInside() {
        val bar = IntSize(200, 50)
        val area = IntSize(1000, 800)
        assertEquals(IntOffset(200, 242), barPosition(Rect(250f, 300f, 350f, 320f), bar, area, 8))
        assertEquals(IntOffset(0, 38), barPosition(Rect(0f, 10f, 40f, 30f), bar, area, 8))
        assertEquals(IntOffset(800, 742), barPosition(Rect(960f, 800f, 1000f, 820f), bar, area, 8))
    }

    @Test
    fun theKeysOfTheUxSpecAreUnderstood() {
        assertEquals(Shortcut.Study(StudyAction.EXPLAIN), shortcut(Key.E, ctrl = true, shift = false))
        assertEquals(Shortcut.Study(StudyAction.EXPAND), shortcut(Key.E, ctrl = true, shift = true))
        assertEquals(Shortcut.Study(StudyAction.SHORTEN), shortcut(Key.S, ctrl = true, shift = true))
        assertEquals(Shortcut.Study(StudyAction.ASK), shortcut(Key.K, ctrl = true, shift = false))
        assertEquals(Shortcut.Study(StudyAction.TEST), shortcut(Key.T, ctrl = true, shift = false))
        assertEquals(Shortcut.Find, shortcut(Key.F, ctrl = true, shift = false))
        assertEquals(Shortcut.ToggleChat, shortcut(Key.B, ctrl = true, shift = false))
        assertEquals(Shortcut.Close, shortcut(Key.Escape, ctrl = false, shift = false))
        assertNull(shortcut(Key.E, ctrl = false, shift = false))
    }
}
