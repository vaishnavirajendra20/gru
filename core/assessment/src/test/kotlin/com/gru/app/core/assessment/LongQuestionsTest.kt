package com.gru.app.core.assessment

import com.gru.app.core.model.TestConfig
import com.gru.app.core.model.TestPaper
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TRANSFORMER = "A transformer consists of a primary coil, a secondary coil and a soft iron core."

class LongQuestionsTest {
    @Test
    fun longAndCompareQuestionsCarryStructuredRubrics() =
        runTest {
            val long = Explain().make(slot(INERTIA))!!
            assertEquals(3, long.rubric.marks)
            assertEquals(listOf(true, true, false), long.rubric.points.map { it.required })
            val compare = Compare().make(slot(ACIDS))!!
            assertEquals(2, compare.rubric.marks)
            assertEquals("acid is a proton acceptor", compare.rubric.commonErrors.first())
        }

    @Test
    fun problemsAndLabellingAreBuiltFromThePassage() =
        runTest {
            val problem = FormulaProblem().make(slot(FORCE))!!
            assertEquals(3, problem.rubric.marks)
            assertTrue(problem.answerKey.startsWith("F = m * a"))
            val parts = Labelling().make(slot(TRANSFORMER))!!
            assertEquals(listOf("primary coil", "secondary coil", "soft iron core"), parts.rubric.points.map { it.text })
            assertNull(Labelling().make(slot(INERTIA)))
        }

    @Test
    fun theKeyIsNotInWhatIsAskedAndTheReviewSheetHasIt() =
        runTest {
            val question = TermMcq().make(slot(INERTIA))!!
            val asked = question.asAsked()
            assertNull(asked.correct)
            assertEquals("", asked.answerKey)
            assertEquals("", asked.sources.single().quote)
            assertEquals(question.rubric.marks, asked.rubric.marks)
            assertFalse(asked.rubric.points.any { it.text.isNotEmpty() })
            val sheet = rubricSheet(TestPaper("t", "Quiz", TestConfig(emptyList(), 1, emptySet()), listOf(question), 0))
            assertTrue("(key)" in sheet && "reviewer:" in sheet)
        }
}
