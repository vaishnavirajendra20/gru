package com.gru.app.core.retrieval

import com.gru.app.core.model.ContextPackage
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.EvidenceLabel
import com.gru.app.core.model.SearchHit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContextAssemblerTest {
    // Six chunks on two pages; a word is a token.
    private val chunks =
        (0..5).map { DocumentChunk("d", it / 3 + 1, it, null, "chunk $it says something", sectionPath = "Cells") }

    private fun assembler(window: Int = 2048) =
        ContextAssembler(
            { _, at -> chunks.filter { it.position in at - 1..at + 1 } },
            { window },
            { text -> text.split(' ', '\n').count { it.isNotEmpty() } },
        )

    private fun hit(chunk: DocumentChunk) = SearchHit("Notes", chunk, "", 1.0)

    private fun assemble(
        positions: List<Int>,
        window: Int = 2048,
    ): ContextPackage =
        runBlocking {
            assembler(window).assemble("q", positions.map { Candidate(hit(chunks[it])) }, Spend(fixed = 20, reserved = 100))
        }

    @Test
    fun theBestPassageIsWidenedWithinItsPageAndAllAreCitedInOrder() {
        val made = assemble(listOf(2, 4))
        assertEquals(listOf("C1", "C2"), made.evidence.map { it.citationId })
        // Chunk 3 is on the next page, so it is not added; the second passage is left as found.
        assertEquals(listOf(listOf(1, 2), listOf(4)), made.evidence.map { it.source.positions })
        assertEquals("Cells\nchunk 1 says something\nchunk 2 says something", made.evidence.first().text)
        assertTrue(made.evidence.all { it.label == EvidenceLabel.ORIGINAL })
        assertEquals(made, assemble(listOf(2, 4)))
    }

    @Test
    fun theBudgetIsNeverExceeded() {
        for (window in 0..300) {
            val made = assemble(listOf(0, 2, 4), window)
            val budget = made.budget
            assertTrue("window $window", made.evidence.isEmpty() || budget.used + budget.reservedForAnswer <= window)
        }
        // Room for one passage and no widening.
        assertEquals(listOf(listOf(0)), assemble(listOf(0, 4), 140).evidence.map { it.source.positions })
    }

    @Test
    fun repeatsUnsureTextAndLoneSummariesAreLeftOut() =
        runBlocking {
            val one = DocumentChunk("d", 1, 0, null, "Cells hold a nucleus and walls")
            val repeat = DocumentChunk("e", 1, 0, null, "cells hold a  nucleus")
            val unsure = DocumentChunk("f", 1, 0, null, "Ce11s ho1d", confidence = 0.5f)
            val spend = Spend(0, 0)

            suspend fun ids(vararg given: Candidate) =
                ContextAssembler().assemble("q", given.toList(), spend).evidence.map { it.source.documentId }

            assertEquals(listOf("d"), ids(Candidate(hit(one)), Candidate(hit(repeat)), Candidate(hit(unsure))))
            // With nothing better, unsure text is still offered.
            assertEquals(listOf("f"), ids(Candidate(hit(unsure))))
            assertEquals(emptyList<String>(), ids(Candidate(hit(one), EvidenceLabel.AI_SUMMARY)))
        }
}
