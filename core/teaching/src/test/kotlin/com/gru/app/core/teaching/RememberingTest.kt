package com.gru.app.core.teaching

import com.gru.app.core.database.MemoryStore
import com.gru.app.core.memory.LearningMemory
import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.Depth
import com.gru.app.core.model.MemoryRecord
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.model.SourceRef
import com.gru.app.core.model.StudyAction
import com.gru.app.core.retrieval.GroundedResult
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class Kept2 : MemoryStore {
    val all = mutableListOf<MemoryRecord>()

    override suspend fun current() = all.toList()

    override suspend fun add(record: MemoryRecord) {
        all += record
    }

    override suspend fun update(record: MemoryRecord) = Unit

    override suspend fun replace(
        old: MemoryRecord,
        record: MemoryRecord,
    ) = Unit

    override suspend fun forget(record: MemoryRecord) = Unit

    override suspend fun forgetAll() = all.clear()
}

class RememberingTest {
    private val seen = mutableListOf<ActionContext>()
    private val answers =
        ActionHandler { context ->
            flow {
                seen += context
                emit(ActionEvent.Done(GroundedResult.Answered("Yes.", emptyList(), why = "Because.")))
            }
        }
    private val dispatcher = ActionDispatcher(memory = LearningMemory(Kept2())).register(answers, StudyAction.ASK)

    private suspend fun ask(
        question: String,
        signals: Signals = Signals(level = Depth.INTERMEDIATE),
    ): GroundedResult {
        val request = ActionRequest(StudyAction.ASK, SourceRef("d", "Book", 1, emptyList()), "", "", question = question)
        val events = dispatcher.dispatch(ActionContext(request, RetrievalScope.LIBRARY, signals = signals)).toList()
        return (events.last() as ActionEvent.Done).result
    }

    @Test
    fun aStatementIsRememberedAndTheModelIsNotAsked() =
        runTest {
            assertEquals(GroundedResult.Remembered(listOf("you prefer simple")), ask("I prefer simple explanations"))
            assertTrue(seen.isEmpty())
        }

    @Test
    fun whatIsRememberedReachesTheRequestItBearsOnAndNoOther() =
        runTest {
            ask("I prefer simple explanations")
            ask("I prefer hints first")
            val told = ask("Why does ice float?") as GroundedResult.Answered
            assertEquals(Depth.BEGINNER, seen.last().signals.level)
            assertEquals("Because. Gru remembered: you prefer simple explanations.", told.why)
            ask("Solve 2x = 8")
            assertEquals(TeachingMode.LEARN_WITH_ME, seen.last().mode)
            ask("What is inertia?")
            assertEquals(emptyList<String>(), seen.last().memory)
            ask("Why does ice float?", Signals(level = Depth.EXAM, levelChosen = true))
            assertEquals(Depth.EXAM, seen.last().signals.level)
        }
}
