package com.gru.app.feature.reader

import com.gru.app.core.retrieval.GroundedResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderChatTest {
    private val notFound = GroundedResult.NotInFiles(byModel = true, passages = emptyList())
    private val gate = CompletableDeferred<GroundedResult>()
    private var asked = 0

    @Test
    fun aTurnRunsUntilItsResultArrives() =
        runTest {
            val chat = ReaderChat(backgroundScope) { _, _ -> gate.await() }
            chat.ask("What is a cell?")
            runCurrent()
            assertTrue(
                chat.turns.value
                    .single()
                    .running,
            )
            gate.complete(notFound)
            runCurrent()
            assertEquals(ChatTurn("What is a cell?", result = notFound), chat.turns.value.single())
        }

    @Test
    fun stopEndsTheTurnAndTryAgainAsksOnceMore() =
        runTest {
            val chat =
                ReaderChat(backgroundScope) { _, _ ->
                    asked++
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
    fun theWordsAskedAboutAreSentAndKeptForTryAgain() =
        runTest {
            val sent = mutableListOf<String?>()
            val chat =
                ReaderChat(backgroundScope) { _, about ->
                    sent += about
                    notFound
                }
            chat.attach("cells divide")
            chat.ask("Why?")
            runCurrent()
            assertEquals(null, chat.about.value)
            chat.retry()
            runCurrent()
            assertEquals(listOf<String?>("cells divide", "cells divide"), sent)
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
