package com.gru.app.core.assessment

import com.gru.app.core.model.QuestionSource
import com.gru.app.core.verification.Fit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class NumberMarkingTest {
    @Test
    fun rightAnswersWrittenTheUsualWaysAreRight() {
        listOf(
            "9.8 m/s²" to "9.8 m/s^2",
            "10 m s^-1" to "10 m/s",
            "5 kg m/s" to "5 kg m/s",
            "3 × 10^8 m/s" to "3 × 10^8 m/s",
            "1,000 J" to "1000 J",
            "v = 20 m/s after 5 s" to "20 m/s",
            "v = 20 m/s (since u = 0)" to "20 m/s",
            "3/4" to "0.75",
            "−9.8" to "−9.8",
        ).forEach { (said, wanted) -> assertEquals(said, Fit.CORRECT, valueFit(said, wanted)) }
    }

    @Test
    fun wrongAnswersAreNotRight() {
        listOf("−5" to "5", "1/2" to "2", "26 °C" to "25 °C", "20 s" to "20 m/s")
            .forEach { (said, wanted) -> assertNotEquals(said, Fit.CORRECT, valueFit(said, wanted)) }
    }

    @Test
    fun unitsAndNumbersAsStudentsWriteThem() {
        listOf(
            "20 ms^-1" to "20 m/s",
            "20 metres per second" to "20 m/s",
            "5 newtons" to "5 N",
            "298 K" to "25 °C",
            "2π" to "6.28",
            "√2" to "1.414",
            "sqrt(16)" to "4",
            "√(9+16) = 5" to "5",
            "– 5" to "-5",
            "I got 12 J, using KE = 1/2 m v^2" to "12 J",
        ).forEach { (said, wanted) -> assertEquals(said, Fit.CORRECT, valueFit(said, wanted)) }
    }

    @Test
    fun oneSchemeAnswerIsWorthAllTheMarksOfItsQuestion() {
        val questions = pastPaper("1. Calculate the voltage. [2]", "1. 12 V", QuestionSource("d", "p", 1, ""))
        assertEquals(2, questions.single().rubric.marks)
    }

    @Test
    fun papersNumberedAndSplitInOtherWaysAreRead() {
        val paper = "Question 1: A car moves.\n(i) Find its speed [2]\n(ii) Find its momentum [2]\n[Turn over]\nEND OF PAPER"
        val question = pastPaper(paper, null, QuestionSource("d", "p", 1, "")).single()
        assertEquals("A car moves.\n(i) Find its speed\n(ii) Find its momentum", question.text)
    }
}
