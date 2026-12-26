package com.gru.app.core.learning

import com.gru.app.core.model.Evidence
import com.gru.app.core.model.EvidenceSource
import com.gru.app.core.model.MistakeKind
import com.gru.app.core.model.StudyConcept
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MistakesTest {
    private val concepts = listOf(StudyConcept("force", "Force"), StudyConcept("mole", "Mole"))

    private fun answer(
        at: Long,
        share: Float,
        vararg mistakes: MistakeKind,
        helped: Boolean = false,
    ) = Evidence("force", EvidenceSource.TEST, "$at", at, share = share, helped = helped, mistakes = mistakes.toSet())

    private fun history(vararg evidence: Evidence) = mistakeHistory(concepts, evidence.toList())

    @Test
    fun `a mistake is corrected by an unhelped right answer and can come back`() {
        val wrong = answer(1, 0f, MistakeKind.UNITS)
        assertEquals(MistakeStatus.OPEN, history(wrong).single().status)
        assertFalse(history(wrong).single().recurring)
        assertTrue(history(wrong, answer(2, 0f, MistakeKind.UNITS)).single().recurring)
        assertEquals(MistakeStatus.OPEN, history(wrong, answer(2, 1f, helped = true)).single().status)
        assertEquals(MistakeStatus.CORRECTED, history(wrong, answer(2, 1f)).single().status)
        val back = history(wrong, answer(2, 1f), answer(3, 0f, MistakeKind.UNITS)).single()
        assertEquals(MistakeStatus.BACK, back.status)
        assertEquals(2, back.times)
        assertEquals(1, back.corrections)
    }

    @Test
    fun `leaving something out is not a wrong idea, and only related mistakes are brought up`() {
        assertTrue(history(answer(1, 0f, MistakeKind.MISSING)).isEmpty())
        val kept = history(answer(1, 0f, MistakeKind.WRONG_CLAIM))
        assertEquals(1, relevantMistakes("What do forces do?", kept).size)
        assertTrue(relevantMistakes("What is a mole?", kept).isEmpty())
    }
}
