package com.gru.app.core.assessment

import com.gru.app.core.model.MistakeKind
import com.gru.app.core.model.TestAnswer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GraderTest {
    private val grader = Grader()

    @Test
    fun aDefinitionInTheSameWordsGetsItsMarkAndTheOppositeDoesNot() =
        runTest {
            val question = TermDefinition().make(slot(INERTIA))!!
            val right = grader.grade(question, TestAnswer("q", question.answerKey))
            assertEquals(right.outOf, right.marks)
            val opposite = grader.grade(question, TestAnswer("q", "Inertia is the tendency of a body to change its state of rest."))
            assertTrue(opposite.marks < opposite.outOf)
            val none = grader.grade(question, TestAnswer("q"))
            assertEquals(MistakeKind.NOT_ANSWERED, none.mistakes.single().kind)
        }

    @Test
    fun aClaimOnlyTheModelBearsOutNeverGetsFullMarks() =
        runTest {
            val question = TermDefinition().make(slot(INERTIA))!!
            val yes = Grader { _, _, answer -> Judgement(true, answer) }
            val marked = yes.grade(question, TestAnswer("q", "It is a sort of glue inside heavy things."))
            assertTrue(marked.marks < marked.outOf)
            assertTrue(marked.needsReview)
            val unquoted = Grader { _, _, _ -> Judgement(true, "words never written") }
            assertEquals(0, unquoted.grade(question, TestAnswer("q", "Glue inside heavy things.")).marks)
        }

    @Test
    fun methodAndValueAreMarkedApart() =
        runTest {
            val problem = FormulaProblem().make(slot(FORCE))!!
            val formula = formulaIn(FORCE)!!
            val (a, b, value) = formula.worked(1)!!
            assertEquals(3, grader.grade(problem, TestAnswer("q", "F = ma = $a × $b = $value")).marks)
            val slip = grader.grade(problem, TestAnswer("q", "F = m × a = $a × $b = 999"))
            assertEquals(1, slip.marks)
            assertEquals(MistakeKind.CALCULATION, slip.mistakes.single().kind)
            assertEquals(2, grader.grade(problem, TestAnswer("q", value)).marks)
        }

    @Test
    fun aPickedOptionIsMarkedByRuleAndTheFeedbackSaysWhatWasWrong() =
        runTest {
            val question = TermMcq().make(slot(INERTIA))!!
            val wrong = (question.correct!! + 1) % question.options.size
            val marked = grader.grade(question, TestAnswer("q", choice = wrong))
            assertEquals(0, marked.marks)
            assertFalse(marked.needsReview)
            assertTrue(marked.feedback.startsWith("You wrote"))
            assertTrue("page 1" in marked.feedback)
        }
}
