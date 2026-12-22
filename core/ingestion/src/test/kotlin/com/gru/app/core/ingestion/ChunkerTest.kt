package com.gru.app.core.ingestion

import com.gru.app.core.model.DocumentPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChunkerTest {
    private fun chunk(vararg pages: String) = Chunker.chunk(pages.mapIndexed { i, text -> DocumentPage("d", i + 1, text) })

    @Test
    fun splitsAtHeadingsAndKeepsThePage() {
        val chunks =
            chunk(
                "Newton's laws\nA body stays at rest unless a force acts.\n2.1 Momentum\nMomentum is mass times velocity.",
                "It is conserved in collisions.",
            )
        assertEquals(listOf(1, 1, 2), chunks.map { it.page })
        assertEquals(listOf("Newton's laws", "2.1 Momentum", "2.1 Momentum"), chunks.map { it.heading })
        assertEquals(listOf(0, 1, 2), chunks.map { it.position })
    }

    @Test
    fun aWrappedSentenceIsNotAHeading() {
        val chunks = chunk("The rate of a reaction depends on the\nConcentration of the reactants\nand on temperature.")
        assertEquals(1, chunks.size)
        assertEquals(null, chunks.single().heading)
    }

    @Test
    fun longTextIsCutBetweenSentences() {
        val text = "This sentence is repeated to make a long page. ".repeat(80)
        val chunks = chunk(text)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.text.length <= 1201 && it.text.endsWith(".") })
    }

    @Test
    fun emptyPagesGiveNoChunks() {
        assertEquals(0, chunk("", "  \n ").size)
    }
}
