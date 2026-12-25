package com.gru.app.core.assessment

import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.TestConfig
import com.gru.app.core.model.TestSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class McqTest {
    @Test
    fun theRuleChecksCatchWhatGivesAQuestionAway() {
        val fine = listOf("velocity", "mass", "speed", "energy")
        assertEquals(emptyList<String>(), mcqProblems("Which is a vector?", fine, 0))
        assertTrue(mcqProblems("Which?", listOf("a", "a.", "b"), 0).isNotEmpty())
        assertTrue(mcqProblems("Which?", listOf("mass", "speed", "All of the above"), 0).isNotEmpty())
        assertTrue(mcqProblems("Which?", listOf("a very long and careful right answer indeed", "no", "yes"), 0).isNotEmpty())
        assertTrue(mcqProblems("Is velocity a vector?", fine, 0).isNotEmpty())
        assertTrue(mcqProblems("Which?", fine, 4).isNotEmpty())
    }

    @Test
    fun definitionsAreReadFromAPassage() {
        assertEquals(listOf("inertia", "mass"), definitions(INERTIA).map { it.term })
        assertEquals(listOf("acid", "base"), definitions(ACIDS).map { it.term })
        assertEquals("a proton donor", definitions(ACIDS).first().meaning)
    }

    @Test
    fun aQuestionBuiltFromThePassageHasExactlyOneRightOptionAndAlwaysComesOutTheSame() =
        runTest {
            val question = TermMcq().make(slot(INERTIA))!!
            assertEquals(question, TermMcq().make(slot(INERTIA)))
            assertEquals("inertia", question.options[question.correct!!])
            assertEquals(question.options.size, question.options.distinct().size)
            assertEquals(question.options.size, question.rationales.size)
            assertTrue(question.sources.single().quote in INERTIA)
            assertNull(TermMcq().make(slot("Nothing here says what anything means at all.")))
        }

    @Test
    fun aCalculationIsKeyedByTheMathsEngine() =
        runTest {
            val formula = formulaIn(FORCE)!!
            assertEquals("force", formula.names["F"])
            val question = FormulaMcq().make(slot(FORCE, seed = 1))!!
            val (a, b, value) = formula.worked(1)!!
            assertEquals((a * b).toString(), value)
            assertEquals(value, question.options[question.correct!!])
        }

    @Test
    fun theWriterGivesWhatItCanAndSaysWhatWasAsked() =
        runTest {
            val config = TestConfig(listOf(TestSource("doc")), 3, setOf(QuestionType.MCQ))
            val plan = planEvidence(listOf(hit(INERTIA), hit(FORCE, 2), hit("Too little to ask.", 3)), 3)
            val written = QuestionWriter(listOf(FormulaMcq(), TermMcq())).write(config, plan)
            assertEquals(3, written.asked)
            assertEquals(written.questions.indices.map { "q${it + 1}" }, written.questions.map { it.id })
            assertEquals(
                written.questions.size,
                written.questions
                    .map { it.text }
                    .distinct()
                    .size,
            )
        }
}
