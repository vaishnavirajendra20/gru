package com.gru.app.core.memory

import com.gru.app.core.aiapi.FakeLanguageModelProvider
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.Role
import com.gru.app.core.reliability.PromptRunner
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.reliability.StructuredGenerator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SessionTest {
    private val store = FakeConversationStore()
    private val provider = FakeLanguageModelProvider()
    private var next = 0
    private val sessions = SessionManager(store, { 1L }, { "id${next++}" })
    private val builder = ContextBuilder(store, provider, StructuredGenerator(PromptRunner(provider)), { 1L }, { "id${next++}" })

    /** The fake counts words, so a window of 800 leaves room for a few 100-word messages. */
    private suspend fun load() {
        provider.load(ModelCatalogue.models.first().asset, File("unused"), LoadConfig(contextLength = 800))
    }

    private suspend fun conversation(turns: Int): String {
        val id = sessions.start("  What is   a cell? ").id
        repeat(turns) {
            sessions.add(id, Role.USER, "question$it " + "word ".repeat(99))
            sessions.add(id, Role.ASSISTANT, "answer$it " + "word ".repeat(99))
        }
        sessions.add(id, Role.USER, "last question")
        return id
    }

    private suspend fun build(id: String) = builder.build(id, Prompts.TUTOR_BASIC, maxAnswerTokens = 100)

    @Test
    fun aShortConversationIsSentAsWritten() =
        runTest {
            load()
            val id = conversation(1)
            val context = build(id)
            assertEquals(3, context.turns.size)
            assertNull(context.earlier)
            assertTrue(provider.requests.isEmpty())
            assertEquals("What is a cell?", sessions.conversations().single().title)
        }

    @Test
    fun olderTurnsBecomeASummaryOnceAndTheMessagesStay() =
        runTest {
            load()
            val id = conversation(4)
            provider.reply = { listOf("""{"summary":"Talked about cells."}""") }
            val context = build(id)
            assertEquals(Role.SYSTEM, context.turns.first().role)
            assertTrue(
                context.turns
                    .first()
                    .text
                    .endsWith("Talked about cells."),
            )
            assertEquals(Role.USER, context.turns[1].role)
            assertEquals("last question", context.turns.last().text)
            assertTrue(context.turns.size < 9)
            assertTrue(context.earlier!!.byModel)
            assertEquals(9, sessions.session(id).messages.size)
            build(id)
            assertEquals(1, provider.requests.size) // no new summary the second time
        }

    @Test
    fun anUnusableSummaryLeavesOlderTurnsOutAndSaysSo() =
        runTest {
            load()
            val id = conversation(4)
            provider.reply = { listOf("not json") }
            val context = build(id)
            assertFalse(context.earlier!!.byModel)
            assertTrue(context.turns.none { it.role == Role.SYSTEM })
            assertEquals("last question", context.turns.last().text)
        }

    @Test
    fun theSummaryIsNotConstrainedAndOneWithoutWordsIsNotKept() =
        runTest {
            load()
            val id = conversation(4)
            provider.reply = { listOf("""{"summary":", "}""") }
            val context = build(id)
            assertFalse(context.earlier!!.byModel)
            assertTrue(provider.requests.all { it.outputSchema == null })
        }

    @Test
    fun unansweredQuestionsAreLeftOutAndOnlyARepliedTurnCanBeDropped() =
        runTest {
            load()
            val id = conversation(0)
            sessions.add(id, Role.USER, "asked again")
            assertEquals(listOf("asked again"), build(id).turns.map { it.text })
            sessions.dropLastReply(id)
            assertEquals(2, sessions.session(id).messages.size)
            sessions.add(id, Role.ASSISTANT, "reply")
            sessions.dropLastReply(id)
            assertEquals(
                Role.USER,
                sessions
                    .session(id)
                    .messages
                    .last()
                    .role,
            )
        }

    @Test
    fun exportHasEveryMessageAndClearRemovesEverything() =
        runTest {
            val id = conversation(1)
            val text = sessions.export(id)
            assertTrue(text.startsWith("What is a cell?"))
            assertTrue("You: last question" in text && "Model: answer0" in text)
            sessions.clear(id)
            assertTrue(sessions.conversations().isEmpty())
            assertTrue(sessions.session(id).messages.isEmpty())
        }
}
