package com.gru.app.core.assessment

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val LAMINATED = "The core is laminated because this reduces the energy lost to eddy currents."

class ShortQuestionsTest {
    @Test
    fun aPointMustBeInThePassageAndNotInTheQuestion() {
        val good = openProblems("Why is mass linked to inertia?", listOf("Mass is a measure of inertia"), INERTIA)
        assertEquals(emptyList<String>(), good)
        assertTrue(openProblems("Why is mass linked to inertia?", listOf("Einstein showed energy equals mass"), INERTIA).isNotEmpty())
        assertTrue(openProblems("Is mass a measure of inertia?", listOf("Mass is a measure of inertia"), INERTIA).isNotEmpty())
        assertTrue(openProblems("Why?", emptyList(), INERTIA).isNotEmpty())
    }

    @Test
    fun definitionsAndReasonsAreAskedFromThePassage() =
        runTest {
            val definition = TermDefinition().make(slot(INERTIA))!!
            assertEquals("What is meant by inertia?", definition.text)
            assertTrue(definition.answerKey.startsWith("Inertia is the tendency"))
            val reason = ReasonShort().make(slot(LAMINATED))!!
            assertEquals("Explain why this is so: \"The core is laminated\".", reason.text)
            assertEquals(
                "This reduces the energy lost to eddy currents",
                reason.rubric.points
                    .single()
                    .text,
            )
            assertNull(ReasonShort().make(slot(INERTIA)))
        }

    @Test
    fun aFalseStatementDiffersFromTheTrueOneAndIsKeyedFalse() =
        runTest {
            val sentence = "The resistance of a metal increases when its temperature rises."
            assertEquals("The resistance of a metal decreases when its temperature rises.", falsified(sentence, 0))
            assertNull(falsified("Mass is a measure of inertia.", 0))
            val asFalse = TrueFalse().make(slot(sentence, seed = 0))!!
            assertEquals("False", asFalse.options[asFalse.correct!!])
            assertEquals(2, asFalse.rubric.marks)
            val asTrue = TrueFalse().make(slot(sentence, seed = 1))!!
            assertEquals("True", asTrue.options[asTrue.correct!!])
        }
}
