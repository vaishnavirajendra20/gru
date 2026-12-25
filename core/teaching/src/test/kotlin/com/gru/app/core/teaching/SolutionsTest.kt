package com.gru.app.core.teaching

import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.model.SourceRef
import com.gru.app.core.model.StudyAction
import com.gru.app.core.retrieval.GroundedResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val PROBLEM = "Solve 2x + 6 = 14"
private const val RIGHT = "Subtract 6, so 2x = 8. Halving gives x = 4."
private const val WRONG = "Add 6, so 2x = 20. Halving gives x = 10."

class SolutionsTest {
    private var disagreements = 0
    private val asked = mutableListOf<String>()

    private val context =
        ActionContext(
            ActionRequest(StudyAction.ASK, SourceRef("doc", "Algebra", 1, emptyList()), "", "", question = PROBLEM),
            RetrievalScope.LIBRARY,
        )

    /** The model writes [replies], in order. */
    private fun solutions(vararg replies: String): Solutions {
        val left = replies.toMutableList()
        return Solutions(
            { words, _ ->
                asked += words
                GroundedResult.Answered(left.removeAt(0), emptyList())
            },
            Calculator(),
            { disagreements++ },
        )
    }

    private suspend fun whole(vararg replies: String) = solutions(*replies).whole(context, PROBLEM) as GroundedResult.Guided

    @Test
    fun aRightSolutionIsShownWithItsAnswerChecked() =
        runTest {
            val made = whole(RIGHT)
            assertEquals(RIGHT, made.text)
            assertEquals("x = 4", made.checked)
            assertEquals(0, disagreements)
        }

    @Test
    fun aWrongOneIsAskedForAgainWithTheCalculatedAnswer() =
        runTest {
            val made = whole(WRONG, RIGHT)
            assertEquals(RIGHT, made.text)
            assertEquals(1, disagreements)
            assertEquals("Solve this step by step: $PROBLEM The answer is x = 4.", asked.last())
        }

    @Test
    fun wrongTwiceLeavesOnlyTheCalculatedAnswer() =
        runTest {
            val made = whole(WRONG, WRONG)
            assertEquals("x = 4", made.checked)
            assertEquals(false, "10" in made.text)
        }

    @Test
    fun hintsAreNeverDrawnFromAWrongSolution() =
        runTest {
            assertNull(solutions(WRONG).sound(context, PROBLEM))
        }

    @Test
    fun aProblemThatCannotBeCalculatedIsNotMarkedChecked() =
        runTest {
            val made = solutions("The wall holds it in, with 3 layers.").whole(context, "Why does a plant cell keep its shape?")
            assertNull((made as GroundedResult.Guided).checked)
        }
}
