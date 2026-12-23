package com.gru.app.feature.reader

import com.gru.app.core.retrieval.GroundedResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderChatTest {
    private val notFound = GroundedResult.NotInFiles(byModel = true, passages = emptyList())
    private val gate = CompletableDeferred<GroundedResult>()
    private var asked = 0

    @Test
    fun theDraftShowsWhileWritingAndIsDroppedAtTheEnd() =
        runTest {
            val chat =
                ReaderChat(backgroundScope) { _, onDraft ->
                    onDraft("A cell is")
                    gate.await()
                }
            chat.ask("What is a cell?")
            runCurrent()
            assertEquals(
                "A cell is",
                chat.turns.value
                    .single()
                    .draft,
            )
            gate.complete(notFound)
            runCurrent()
            assertEquals(ChatTurn("What is a cell?", result = notFound), chat.turns.value.single())
        }

    @Test
    fun stopDropsTheUncheckedDraftAndTryAgainAsksOnceMore() =
        runTest {
            val chat =
                ReaderChat(backgroundScope) { _, onDraft ->
                    asked++
                    onDraft("Half")
                    gate.await()
                }
            chat.ask("Question")
            runCurrent()
            chat.stop()
            assertEquals(ChatTurn("Question", stopped = true), chat.turns.value.single())
            chat.retry()
            gate.complete(notFound)
            runCurrent()
            assertEquals(2, asked)
            assertEquals(
                notFound,
                chat.turns.value
                    .single()
                    .result,
            )
        }

    @Test
    fun aSecondQuestionWaitsForTheFirst() =
        runTest {
            val chat = ReaderChat(backgroundScope) { _, _ -> gate.await() }
            chat.ask("One")
            chat.ask("Two")
            chat.ask(" ")
            assertEquals(listOf("One"), chat.turns.value.map { it.question })
        }
}
