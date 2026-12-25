package com.gru.app.core.assessment

import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.Level
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.TestConfig
import com.gru.app.core.model.TestMode
import com.gru.app.core.model.TestSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TestRequestTest {
    private val source = listOf(TestSource("doc"))

    @Test
    fun everyPresetMakesAValidRequest() {
        Preset.entries.forEach { assertEquals(it.name, emptyList<RequestProblem>(), it.config(source).problems()) }
    }

    @Test
    fun whatIsWrongIsNamed() {
        val bad = TestConfig(emptyList(), 0, emptySet(), from = Level.TRANSFER, to = Level.RECALL, minutes = 0, language = "fr")
        assertEquals(
            listOf(
                RequestProblem.NO_SOURCE,
                RequestProblem.BAD_COUNT,
                RequestProblem.NO_TYPE,
                RequestProblem.LEVELS_REVERSED,
                RequestProblem.BAD_TIME,
                RequestProblem.LANGUAGE,
            ),
            bad.problems(),
        )
        val pages = TestConfig(listOf(TestSource("doc", 5, 2)), 3, setOf(QuestionType.MCQ))
        assertEquals(listOf(RequestProblem.BAD_PAGES), pages.problems())
        val paper = TestConfig(emptyList(), 0, emptySet(), mode = TestMode.PAST_PAPER)
        assertEquals(listOf(RequestProblem.NO_PAPER), paper.problems())
        assertEquals(emptyList<RequestProblem>(), paper.copy(paperId = "p").problems())
    }

    @Test
    fun questionsAreSpreadOverTheWholeSelection() {
        val passages =
            (0 until 12).map {
                val text = "Passage number $it says quite enough words to ask about."
                SearchHit("Book", DocumentChunk("doc", it + 1, it, "Part ${it / 3}", text), "", 0.0)
            }
        val plan = planEvidence(passages, 4)
        assertEquals(listOf(2, 5, 8, 11), plan.perQuestion.map { it.chunk.page })
        assertEquals(4 to 4, plan.covered to plan.parts)
        assertEquals(30, planEvidence(passages, 30).perQuestion.size)
        assertTrue(planEvidence(emptyList(), 5).perQuestion.isEmpty())
    }
}
