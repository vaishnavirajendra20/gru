package com.gru.app.core.memory

import com.gru.app.core.database.MemoryStore
import com.gru.app.core.model.Depth
import com.gru.app.core.model.ErrorType
import com.gru.app.core.model.MemoryCandidate
import com.gru.app.core.model.MemoryCategory
import com.gru.app.core.model.MemoryRecord
import com.gru.app.core.model.MisconceptionFinding
import com.gru.app.core.model.Provenance
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class Held : MemoryStore {
    val all = mutableListOf<MemoryRecord>()
    private var next = 1L

    override suspend fun current() = all.filter { it.supersededBy == null }.reversed()

    override suspend fun add(record: MemoryRecord) {
        all += record.copy(id = next++)
    }

    override suspend fun update(record: MemoryRecord) {
        all[all.indexOfFirst { it.id == record.id }] = record
    }

    override suspend fun replace(
        old: MemoryRecord,
        record: MemoryRecord,
    ) {
        add(record)
        update(old.copy(supersededBy = all.last().id))
    }

    override suspend fun forget(record: MemoryRecord) {
        all.removeAll { it.about.key == record.about.key }
    }

    override suspend fun forgetAll() = all.clear()
}

private val SLIP = MisconceptionFinding("2 + 2 = 5", ErrorType.ARITHMETIC, 1f, "4", "Again?")

class LearningMemoryTest {
    private val store = Held()
    private val memory = LearningMemory(store) { 1L }

    private suspend fun hear(text: String) = PreferenceExtractor.hear(text)?.candidates?.forEach { memory.remember(it) }

    @Test
    fun onlyStandingStatementsAreHeard() {
        val standing =
            listOf(
                "I prefer hints first",
                "From now on, explain things simply.",
                "I like detailed explanations",
                "Don't give me the answer straight away",
                "My physics exam is on 4 March",
            )
        for (said in standing) assertTrue(said, PreferenceExtractor.hear(said)!!.onlyThat)
        val passing =
            listOf(
                "Explain this simply",
                "Give me a hint",
                "What is in the exam?",
                "Just tell me the answer",
                "Hello there",
                "I like physics",
            )
        for (said in passing) assertNull(said, PreferenceExtractor.hear(said))
        assertEquals(false, PreferenceExtractor.hear("I prefer simple words, what is osmosis and why does it matter?")!!.onlyThat)
    }

    @Test
    fun theSameThingIsKeptOnceAndAChangeKeepsTheHistory() =
        runTest {
            hear("I prefer simple explanations")
            hear("I prefer simple explanations")
            assertEquals(2, store.current().single().times)
            hear("I prefer detailed explanations")
            assertEquals(
                "detailed",
                store
                    .current()
                    .single()
                    .about.value,
            )
            assertEquals(2, store.all.size)
        }

    @Test
    fun aWeakerSourceDoesNotOverwriteWhatTheStudentSaid() =
        runTest {
            hear("I prefer simple explanations")
            memory.remember(
                MemoryCandidate(MemoryCategory.PREFERENCE, "depth", "detailed", Provenance.INFERRED, 0.5f, "guess"),
            )
            assertEquals(
                "simple",
                store
                    .current()
                    .single()
                    .about.value,
            )
        }

    @Test
    fun onlyWhatBearsOnTheRequestIsRecalled() =
        runTest {
            hear("I prefer hints first")
            hear("I prefer simple words")
            hear("My maths exam is in June")
            memory.mistake("algebra", SLIP)
            assertEquals(Recall(), memory.recall(Need.LOOK_UP, "algebra"))
            val explained = memory.recall(Need.EXPLANATION, "algebra")
            assertEquals(Depth.BEGINNER, explained.level)
            assertEquals(listOf("you prefer simple explanations"), explained.lines)
            val problem = memory.recall(Need.PROBLEM, "algebra")
            assertEquals(true, problem.hintsFirst)
            assertEquals(3, problem.lines.size)
            assertEquals(false, problem.repeatedMistake)
            // A mistake made in one file is not brought up in another.
            assertEquals(2, memory.recall(Need.PROBLEM, "cells").lines.size)
            memory.mistake("algebra", SLIP)
            assertEquals(true, memory.recall(Need.PROBLEM, "algebra").repeatedMistake)
            assertTrue(memory.recall(Need.PLANNING, "algebra").lines.any { "exam" in it })
        }
}
