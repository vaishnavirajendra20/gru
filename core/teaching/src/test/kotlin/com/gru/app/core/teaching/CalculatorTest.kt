package com.gru.app.core.teaching

import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.HelpMove
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.model.SourceRef
import com.gru.app.core.model.StudyAction
import com.gru.app.core.retrieval.GroundedResult
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

private const val PROBLEM = "Solve 2x + 6 = 14"

class CalculatorTest {
    private val calculator = Calculator()

    private fun agreement(solution: String) = calculator.agreement(PROBLEM, "x = 4", solution)

    @Test
    fun aSolutionThatHoldsAgrees() {
        assertEquals(Agreement.AGREES, agreement("Subtract 6 from both sides, so 2x = 8. Dividing by 2 gives x = 4."))
        assertEquals(Agreement.AGREES, agreement("$$2x = 14 - 6$$ then $$2x = 8$$ and therefore \\(x = 4\\)."))
    }

    @Test
    fun aWrongLineOrAnswerDisagrees() {
        assertEquals(Agreement.DISAGREES, agreement("Add 6 to both sides, so 2x = 20. Then x = 10."))
        assertEquals(Agreement.DISAGREES, agreement("Take 6 away and halve it. The answer is 5."))
        assertEquals(Agreement.DISAGREES, agreement("2x = 8, so x = 3."))
    }

    @Test
    fun wordsWithNoClaimAreSilent() {
        assertEquals(Agreement.SILENT, agreement("Take the constant to the other side and divide by the coefficient."))
    }

    @Test
    fun linesThatOnlyNameThingsAreNotJudgedAndWrongOnesStillAre() {
        val named = "Let f(x) = 4x^3 - 2x. Then f'(x) = 12x^2 - 2."
        assertNotEquals(Agreement.DISAGREES, calculator.agreement("Differentiate 4x^3 - 2x", "12x^2 - 2", named))
        val wrong = "Expanding gives 3x - 2 = 2x + 5, so x = 7."
        assertEquals(Agreement.DISAGREES, calculator.agreement("Solve 3(x - 2) = 2x + 5", "x = 11", wrong))
        val rounded = "The molar mass is 106.0 g/mol"
        assertNotEquals(Agreement.DISAGREES, calculator.agreement("What is the molar mass of Na2CO3?", "105.99 g/mol", rounded))
    }

    private suspend fun ask(
        question: String,
        other: GroundedResult,
    ): GroundedResult {
        val handler = CalculationHandler({ flowOf(ActionEvent.Done(other)) }, calculator)
        val request =
            ActionRequest(
                StudyAction.ASK,
                SourceRef("doc", "Algebra", 1, emptyList()),
                "",
                "",
                question = question,
                help = null as HelpMove?,
            )
        return (handler.handle(ActionContext(request, RetrievalScope.LIBRARY)).last() as ActionEvent.Done).result
    }

    @Test
    fun aCalculationIsAnsweredByCalculationAndOtherQuestionsByTheFiles() =
        runTest {
            val made = ask("What is 12 * 7?", GroundedResult.NoHistory)
            assertEquals("84", (made as GroundedResult.Calculated).answer)
            assertEquals(GroundedResult.NoHistory, ask("What is inertia?", GroundedResult.NoHistory))
            val unread = GroundedResult.Unverified(emptyList())
            assertEquals(unread, ask("A car goes 60 km in 2 hours. How fast is it?", unread))
        }
}
