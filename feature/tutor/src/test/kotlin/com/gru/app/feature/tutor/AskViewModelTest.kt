package com.gru.app.feature.tutor

import com.gru.app.core.aiapi.FakeLanguageModelProvider
import com.gru.app.core.model.AppError
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.reliability.PromptRunner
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

    @Before fun setMain() = Dispatchers.setMain(main)

    @After fun resetMain() = Dispatchers.resetMain()

    private suspend fun load() {
        provider.load(ModelCatalogue.models.first().asset, File("unused"), LoadConfig(contextLength = 2048))
    }

    @Test
    fun answersThenShowsDone() =
        runTest(main) {
            load()
            provider.reply = { listOf("A cell ", "is a unit.") }
            val model = AskViewModel(PromptRunner(provider))
            model.send("What is a cell?")
            assertEquals(AskPhase.THINKING, model.state.value.phase)
            advanceUntilIdle()
            assertEquals(AskPhase.DONE, model.state.value.phase)
            assertEquals("A cell is a unit.", model.state.value.answer)
        }

    @Test
    fun stopKeepsThePartialAnswerAndRetryStartsAgain() =
        runTest(main) {
            load()
            provider.reply = { List(20) { "x" } }
            provider.tokenDelayMs = 100
            val model = AskViewModel(PromptRunner(provider))
            model.send("count")
            advanceTimeBy(350)
            model.stop()
            advanceUntilIdle()
            assertEquals(AskPhase.STOPPED, model.state.value.phase)
            assertEquals("xxx", model.state.value.answer)
            assertEquals(0, provider.openSessions)
            model.retry()
            advanceUntilIdle()
            assertEquals(AskPhase.DONE, model.state.value.phase)
            assertEquals(20, model.state.value.answer.length)
        }

    @Test
    fun aFailureCanBeRetried() =
        runTest(main) {
            val model = AskViewModel(PromptRunner(provider))
            model.send("hello")
            advanceUntilIdle()
            assertEquals(AppError.ModelMissing, model.state.value.error)
            load()
            model.retry()
            advanceUntilIdle()
            assertEquals(AskPhase.DONE, model.state.value.phase)
        }
}
