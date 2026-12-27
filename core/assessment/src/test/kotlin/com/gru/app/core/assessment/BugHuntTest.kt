package com.gru.app.core.assessment

import com.gru.app.core.model.QuestionSource
import com.gru.app.core.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Faults found by the bug hunt of 2026-12-28. */
class BugHuntTest {
    private val source = QuestionSource("d", "Paper", 1, "")

    @Test
    fun letteredPartsAreNotChoices() {
        val paper = "1. A ball is thrown.\n(a) Find the velocity [2]\n(b) Find the time [3]\n2. Find f(2)"
        val (first, second) = pastPaper(paper, null, source)
        assertEquals(QuestionType.LONG, first.type)
        assertTrue(first.options.isEmpty())
        assertTrue("(b) Find the time" in first.text)
        assertEquals("Find f(2)", second.text)
    }

    @Test
    fun aLongerFormulaIsNotCutShort() {
        assertNull(formulaIn("The energy is E = m*c^2 for any mass."))
        assertEquals("a", formulaIn("The force is F = m*a and it acts along a line.")?.right)
    }

    @Test
    fun aWrongNumberOrAReversedRelationIsNoticed() {
        assertTrue(match("Neon has atomic number 10", "Neon has atomic number 18").opposite)
        assertTrue(match("Pressure is inversely proportional to volume", "Pressure is directly proportional to volume").opposite)
    }

    @Test
    fun schemeValuesCanEarnMarks() {
        assertTrue(listOf("x = 4", "3/4", "−9.8").all(::isValue))
    }
}
