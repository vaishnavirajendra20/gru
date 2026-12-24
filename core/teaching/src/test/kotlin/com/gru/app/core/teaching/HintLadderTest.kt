package com.gru.app.core.teaching

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PROBLEM = "Solve 2x + 6 = 14"
private const val WORKED = "Subtract 6 from both sides to get 2x = 8. Divide both sides by 2 to find x = 4."

class HintLadderTest {
    @Test
    fun anyNewResultIsALeakBeforeTheSolution() {
        assertTrue(addsResults("So x = 4.", PROBLEM))
        assertTrue(addsResults("You will get 8 on the right.", PROBLEM))
        assertFalse(addsResults("What can you take from 14 and from the 6?", PROBLEM))
        assertFalse(addsResults("The discriminant is b^2 - 4ac.", "Solve the quadratic x^2 + 3x + 2 = 0"))
    }

    @Test
    fun theFinalValueIsFoundAndSeen() {
        assertEquals("4", finalValue(PROBLEM, WORKED))
        assertTrue(gives("The answer is 4.", "4", PROBLEM))
        assertFalse(gives("Subtract 6 from 14.", "4", PROBLEM))
        assertNull(finalValue(PROBLEM, "Use the balance method."))
    }

    @Test
    fun partialAndGuidedStopShortOfTheAnswer() {
        val partial = HintLadder.partial(PROBLEM, WORKED)
        val guided = HintLadder.guided(PROBLEM, WORKED)
        for (text in listOf(partial, guided)) {
            assertTrue(text, "2x = 8" in text)
            assertFalse(text, gives(text, "4", PROBLEM))
        }
        assertEquals(HintLadder.GUIDED, HintLadder.guided(PROBLEM, "x = 4."))
    }

    @Test
    fun theSimilarProblemKeepsCoefficientsAndPowers() {
        assertEquals("Solve 2x + 12 = 28", HintLadder.similar(PROBLEM))
        assertNull(HintLadder.similar("Prove that x^2 is never negative"))
    }
}
