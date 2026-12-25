package com.gru.app.core.retrieval

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private val SOURCES =
    mapOf(
        "C1" to "A full turn is 2 pi radians in a circle.",
        "C2" to "The area of a circle is pi r^2 and its circumference is 2 pi r, where r is the radius.",
    )

class RightlyCitedTest {
    @Test
    fun aPassageWithoutTheAnswersKeyWordsGivesWayToOneThatHasThem() {
        assertEquals(listOf("C2"), rightlyCited("The circumference of a circle is 2 pi r.", listOf("C1"), SOURCES))
    }

    @Test
    fun fillerWordsAreNoSignOfSupport() {
        val passage = "The work done by a force is the energy that it transfers."
        val answer = "The organelle that does this is the mitochondrion."
        assertNull(supported(answer, listOf(passage), emptySet(), "Which organelle produces ATP?"))
    }

    @Test
    fun aCitationThatHoldsThemIsKept() {
        assertEquals(listOf("C1"), rightlyCited("A full turn of a circle is 2 pi radians.", listOf("C1"), SOURCES))
        // No passage holds everything, so the model's choice stands.
        assertEquals(listOf("C1"), rightlyCited("The circumference uses radians.", listOf("C1"), SOURCES))
    }
}
