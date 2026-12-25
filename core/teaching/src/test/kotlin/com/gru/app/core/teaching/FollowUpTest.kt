package com.gru.app.core.teaching

import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.Depth
import com.gru.app.core.model.HelpMove
import com.gru.app.core.model.SourceRef
import com.gru.app.core.model.StudyAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private val SOURCE = SourceRef("d", "Physics", 1, emptyList())

private fun typed(question: String) = ActionRequest(StudyAction.ASK, SOURCE, "", "", question = question)

private val LAST =
    Exchange(
        "What is Ohm's law?",
        "Current is proportional to voltage. The formula is V = I R. It holds at constant temperature.",
    )

class FollowUpTest {
    private fun resolve(
        question: String,
        recent: List<Exchange> = listOf(LAST),
    ) = FollowUp.resolve(typed(question), recent)

    @Test
    fun aRequestForSomethingSimplerAsksTheSameAgain() {
        for (said in listOf("Explain that more simply", "I don't get it", "can you explain it a different way?", "I'm confused")) {
            val made = resolve(said)
            assertEquals(said, LAST.question, made.question)
            assertEquals(said, Depth.BEGINNER, made.depth)
        }
        assertEquals(Depth.ADVANCED, resolve("tell me more").depth)
    }

    @Test
    fun whyAndThatPointAtTheLastAnswer() {
        val why = resolve("why?")
        assertEquals("why? (following on from: ${LAST.question})", why.question)
        assertEquals(LAST.answer, why.text)
        assertEquals("It holds at constant temperature.", resolve("explain the last step").text)
        assertEquals("The formula is V = I R.", resolve("what does step 2 use").text)
    }

    @Test
    fun thePreviousFormulaIsTheLastOneSaid() {
        val later = Exchange("Who was Ohm?", "Ohm was a physicist.")
        val made = resolve("can you use the previous formula with 2 amps", listOf(LAST, later))
        assertTrue(made.text, made.text.startsWith("V = I R"))
    }

    @Test
    fun afterAHintTheSameProblemGetsMoreHelp() {
        val hinted = Exchange("Solve 2x + 3 = 11", "What do you have to find?", problem = "Solve 2x + 3 = 11")
        val made = resolve("I don't understand", listOf(hinted))
        assertEquals(HelpMove.STUCK, made.help)
        assertEquals(hinted.problem, made.question)
    }

    @Test
    fun aQuestionThatStandsAloneIsLeftAsItIs() {
        val alone =
            listOf(
                "What is a covalent bond?",
                "Why does ice float on water?",
                "I don't understand how enzymes lower activation energy",
                "Explain that the Earth goes round the Sun",
            )
        for (said in alone) assertEquals(said, typed(said), resolve(said))
        assertEquals(typed("why?"), resolve("why?", emptyList()))
    }
}
