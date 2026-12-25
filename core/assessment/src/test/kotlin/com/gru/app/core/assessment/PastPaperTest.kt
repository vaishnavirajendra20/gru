package com.gru.app.core.assessment

import com.gru.app.core.model.QuestionSource
import com.gru.app.core.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PastPaperTest {
    // Made up for this test; not taken from any real paper.
    private val paper =
        """
        Practice paper: Forces
        Time: 1 hour    Maximum marks: 8
        SECTION A
        1. Which quantity is a vector? [1]
        (a) mass
        (b) velocity
        (c) speed
        (d) energy
        SECTION B
        2. State Newton's first law of motion. (2 marks)
        3. A 2 kg trolley accelerates at 3 m/s^2.
        Find the resultant force on it. [2]
        4. Explain why a passenger moves forward when a bus stops. [3]
        """.trimIndent()

    private val scheme =
        """
        1. (b) [1]
        2. A body stays at rest or in uniform motion [1]
        unless a resultant force acts on it [1]
        Accept: net force, unbalanced force
        Reject: a force is needed to keep it moving
        3. F = ma used [1]
        6 N [1]
        """.trimIndent()

    private val source = QuestionSource("paper", "Practice paper", 1, "")

    @Test
    fun questionsMarksAndSchemeAreReadTogether() {
        val questions = pastPaper(paper, scheme, source)
        assertEquals(4, questions.size)
        assertEquals(QuestionType.MCQ, questions[0].type)
        assertEquals(1, questions[0].correct)
        assertEquals(listOf("mass", "velocity", "speed", "energy"), questions[0].options)
        assertEquals(2, questions[1].rubric.marks)
        assertEquals(listOf("net force, unbalanced force"), questions[1].alternatives)
        assertEquals(listOf("a force is needed to keep it moving"), questions[1].rubric.commonErrors)
        assertEquals("A 2 kg trolley accelerates at 3 m/s^2.\nFind the resultant force on it.", questions[2].text)
        assertEquals(
            "6 N",
            questions[2]
                .rubric.points
                .last()
                .text,
        )
        assertEquals(0, questions[3].rubric.marks)
        assertEquals(60, paperMinutes(paper))
    }

    @Test
    fun withoutASchemeNothingIsMarked() {
        val questions = pastPaper(paper, null, source)
        assertNull(questions[0].correct)
        assertEquals(0, questions.sumOf { it.rubric.marks })
        assertNull(paperMinutes("No time given"))
    }
}
