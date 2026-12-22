package com.gru.app.core.reliability

import com.gru.app.core.aiapi.FakeLanguageModelProvider
import com.gru.app.core.aiapi.LanguageModelProvider
import com.gru.app.core.model.AppError
import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.CompletionReason
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.Role
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class PromptRunnerTest {
    private val provider = FakeLanguageModelProvider()

    private suspend fun loaded(context: Int = 2048): PromptRunner {
        provider.load(ModelCatalogue.models.first().asset, File("unused"), LoadConfig(contextLength = context))
        return PromptRunner(provider)
    }

    private fun spec(
        question: String = "What is a cell?",
        maxTokens: Int = 100,
        schema: String? = null,
    ) = PromptSpec(Prompts.TUTOR_BASIC, listOf(ChatMessage(Role.USER, question)), maxTokens, outputSchema = schema)

    private fun List<GenerationEvent>.text() = filterIsInstance<GenerationEvent.Token>().joinToString("") { it.text }

    @Test
    fun sendsTheVersionedSystemPromptAndPreset() =
        runTest {
            loaded().run(spec().copy(preset = SamplingPreset.PRECISE, stopSequences = listOf("##"))).toList()
            val request = provider.requests.single()
            assertEquals(Role.SYSTEM, request.messages.first().role)
            assertEquals(Prompts.text(Prompts.TUTOR_BASIC), request.messages.first().text)
            assertEquals("What is a cell?", request.messages.last().text)
            assertEquals(0.0, request.sampling.temperature, 0.0)
            assertEquals(listOf("##"), request.stopSequences)
            assertEquals("tutor-basic@1", Prompts.TUTOR_BASIC.toString())
        }

    @Test
    fun streamsInOrderAndClosesTheSession() =
        runTest {
            provider.reply = { listOf("one ", "two ", "three") }
            val events = loaded().run(spec()).toList()
            assertEquals("one two three", events.text())
            assertEquals(GenerationEvent.Completed(CompletionReason.END_OF_TEXT), events.last())
            assertEquals(0, provider.openSessions)
        }

    @Test
    fun cancellingMidStreamLeavesNoSessionOpen() =
        runTest {
            provider.reply = { List(100) { "x" } }
            provider.tokenDelayMs = 10
            val runner = loaded()
            val seen = mutableListOf<GenerationEvent>()
            val job = launch { runner.run(spec()).collect { seen += it } }
            advanceTimeBy(55)
            assertEquals(1, provider.openSessions)
            job.cancel()
            job.join()
            assertEquals(0, provider.openSessions)
            assertEquals(5, seen.size)
        }

    @Test
    fun noModelAndTooLongPromptsNeverReachTheRuntime() =
        runTest {
            val none = PromptRunner(provider).run(spec()).toList()
            assertEquals(listOf(GenerationEvent.Failed(AppError.ModelMissing)), none)
            val long = loaded(context = 256).run(spec(question = "word ".repeat(200))).toList()
            assertEquals(listOf(GenerationEvent.Failed(AppError.PromptTooLong)), long)
            val greedy = loaded(context = 256).run(spec(maxTokens = 250)).toList()
            assertEquals(listOf(GenerationEvent.Failed(AppError.PromptTooLong)), greedy)
            assertTrue(provider.requests.isEmpty())
        }

    @Test
    fun aRuntimeFailureArrivesAsAnEvent() =
        runTest {
            provider.failGeneration = AppError.OutOfMemory
            assertEquals(listOf(GenerationEvent.Failed(AppError.OutOfMemory)), loaded().run(spec()).toList())
            assertEquals(0, provider.openSessions)
        }

    @Test
    fun aSchemaIsPassedOnWhereSupportedAndWrittenIntoThePromptWhereNot() =
        runTest {
            val schema = """{"type":"object"}"""
            loaded().run(spec(schema = schema)).toList()
            assertEquals(schema, provider.requests.last().outputSchema)

            val unconstrained =
                object : LanguageModelProvider by provider {
                    override fun capabilities() = provider.capabilities()?.copy(supportsConstrainedDecoding = false)
                }
            PromptRunner(unconstrained).run(spec(schema = schema)).toList()
            assertNull(provider.requests.last().outputSchema)
            assertTrue(
                provider.requests
                    .last()
                    .messages
                    .first()
                    .text
                    .endsWith(schema),
            )
        }

    @Test
    fun batchingJoinsFastTokensWithoutLosingOrReordering() =
        runTest {
            val source =
                flow {
                    repeat(10) {
                        emit(GenerationEvent.Token("$it"))
                        delay(10)
                    }
                    emit(GenerationEvent.Completed(CompletionReason.END_OF_TEXT))
                }
            val events = source.batchTokens(35).toList()
            assertEquals("0123456789", events.text())
            assertEquals(GenerationEvent.Completed(CompletionReason.END_OF_TEXT), events.last())
            assertTrue(events.size.toString(), events.size <= 5)
        }

    @Test
    fun batchedTextAppearsEvenWhenTheModelPauses() =
        runTest {
            val source =
                flow<GenerationEvent> {
                    emit(GenerationEvent.Token("a"))
                    delay(1_000)
                }
            var shownAt = -1L
            source.batchTokens(30).collect { shownAt = currentTime }
            assertEquals(30, shownAt)
        }
}
