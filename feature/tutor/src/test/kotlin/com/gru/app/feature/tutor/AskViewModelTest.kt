package com.gru.app.feature.tutor

import com.gru.app.core.aiapi.FakeLanguageModelProvider
import com.gru.app.core.database.ConversationStore
import com.gru.app.core.memory.ContextBuilder
import com.gru.app.core.memory.SessionManager
import com.gru.app.core.model.AppError
import com.gru.app.core.model.Conversation
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.Role
import com.gru.app.core.model.SafetyKind
import com.gru.app.core.model.SessionSummary
import com.gru.app.core.model.StoredMessage
import com.gru.app.core.reliability.PromptRunner
import com.gru.app.core.reliability.StructuredGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class AskViewModelTest {
    private val main = StandardTestDispatcher()
    private val provider = FakeLanguageModelProvider()
    private val store = MemoryStore()
    private var next = 0

    @Before fun setMain() = Dispatchers.setMain(main)

    @After fun resetMain() = Dispatchers.resetMain()

    private suspend fun load() {
        provider.load(ModelCatalogue.models.first().asset, File("unused"), LoadConfig(contextLength = 2048))
    }

    private fun viewModel(): AskViewModel {
        val runner = PromptRunner(provider)
        val context = ContextBuilder(store, provider, StructuredGenerator(runner), { 1L }, { "s${next++}" })
        return AskViewModel(runner, SessionManager(store, { 1L }, { "id${next++}" }), context, StructuredGenerator(runner))
    }

    private fun AskViewModel.texts() = state.value.messages.map { it.text }

    @Test
    fun savesBothSidesAndAFollowUpSendsTheHistory() =
        runTest(main) {
            load()
            provider.reply = { listOf("A cell ", "is a unit.") }
            val model = viewModel()
            model.send("What is a cell?")
            assertEquals(AskPhase.THINKING, model.state.value.phase)
            advanceUntilIdle()
            assertEquals(AskPhase.DONE, model.state.value.phase)
            model.send("Say more")
            advanceUntilIdle()
            assertEquals(
                4,
                provider.requests
                    .last()
                    .messages.size,
            ) // system, question, answer, follow-up
            assertEquals(listOf("What is a cell?", "A cell is a unit.", "Say more", "A cell is a unit."), model.texts())
        }

    @Test
    fun aReplyNotFitForAYoungStudentIsStoppedAndNotKept() =
        runTest(main) {
            load()
            provider.reply = { listOf("Sure. ", "Here is how to ", "make a bomb ", "at home.") }
            val model = viewModel()
            model.send("Tell me about reactions")
            advanceUntilIdle()
            assertEquals(SafetyKind.UNSUITABLE_REPLY, model.state.value.safety)
            assertEquals("", model.state.value.answer)
            assertEquals(listOf("Tell me about reactions"), model.texts())
        }

    @Test
    fun aNewScreenResumesAndClearRemoves() =
        runTest(main) {
            load()
            val first = viewModel()
            first.send("hello")
            advanceUntilIdle()
            val second = viewModel()
            advanceUntilIdle()
            assertEquals(listOf("hello", "ok"), second.texts())
            second.open(null)
            advanceUntilIdle()
            assertEquals(emptyList<String>(), second.texts())
            second.open(
                second.state.value.conversations
                    .single()
                    .id,
            )
            advanceUntilIdle()
            second.clear()
            advanceUntilIdle()
            assertEquals(emptyList<Conversation>(), second.state.value.conversations)
        }

    @Test
    fun stopKeepsThePartialAnswerAndRetryReplacesIt() =
        runTest(main) {
            load()
            provider.reply = { List(20) { "x" } }
            provider.tokenDelayMs = 100
            val model = viewModel()
            model.send("count")
            advanceTimeBy(350)
            model.stop()
            advanceUntilIdle()
            assertEquals(AskPhase.STOPPED, model.state.value.phase)
            assertEquals(listOf("count", "xxx"), model.texts())
            assertEquals(0, provider.openSessions)
            model.retry()
            advanceUntilIdle()
            assertEquals(listOf("count", "x".repeat(20)), model.texts())
        }

    @Test
    fun aFailureKeepsTheQuestionAndCanBeRetried() =
        runTest(main) {
            val model = viewModel()
            model.send("hello")
            advanceUntilIdle()
            assertEquals(AppError.ModelMissing, model.state.value.error)
            assertEquals(listOf("hello"), model.texts())
            load()
            model.retry()
            advanceUntilIdle()
            assertEquals(listOf("hello", "ok"), model.texts())
        }
}

/** Enough of the store for one screen; the real one is tested in `core/database`. */
private class MemoryStore : ConversationStore {
    private val list = mutableListOf<Conversation>()
    private val all = mutableListOf<Pair<String, StoredMessage>>()

    override suspend fun create(conversation: Conversation) {
        list.add(0, conversation)
    }

    override suspend fun conversations(): List<Conversation> = list.toList()

    override suspend fun append(
        conversationId: String,
        messageId: String,
        role: Role,
        text: String,
        now: Long,
        source: String?,
    ) {
        all += conversationId to StoredMessage(messageId, all.size + 1, role, text, source)
    }

    override suspend fun messages(conversationId: String) = all.filter { it.first == conversationId }.map { it.second }

    override suspend fun deleteMessage(messageId: String) {
        all.removeAll { it.second.id == messageId }
    }

    override suspend fun summary(conversationId: String): SessionSummary? = null

    override suspend fun saveSummary(
        conversationId: String,
        summaryId: String,
        summary: SessionSummary,
        now: Long,
    ) = Unit

    override suspend fun delete(conversationId: String) {
        list.removeAll { it.id == conversationId }
        all.removeAll { it.first == conversationId }
    }
}
