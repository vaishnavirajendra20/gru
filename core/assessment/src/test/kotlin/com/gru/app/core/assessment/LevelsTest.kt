package com.gru.app.core.assessment

import com.gru.app.core.model.Level
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.TestConfig
import com.gru.app.core.model.TestMode
import com.gru.app.core.model.TestSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelsTest {
    private val makers = listOf(FormulaMcq(), TermMcq(), TrueFalse(), TermDefinition(), FormulaProblem(), Compare(), Classmate())
    private val passages = listOf(INERTIA, ACIDS, FORCE, INERTIA, ACIDS, FORCE).mapIndexed { index, text -> hit(text, index + 1) }

    private suspend fun set(
        from: Level,
        to: Level,
        mode: TestMode = TestMode.PRACTICE,
    ) = QuestionWriter(makers).write(
        TestConfig(listOf(TestSource("doc")), 6, QuestionType.entries.toSet(), mode, from, to),
        planEvidence(passages, 6),
    )

    @Test
    fun aSetKeepsToTheLevelsAskedForAndGoesFromEasyToHard() =
        runTest {
            val easy = set(Level.RECALL, Level.UNDERSTANDING).questions
            assertTrue(easy.isNotEmpty())
            assertTrue(easy.map { it.difficulty.level }.all { it <= Level.UNDERSTANDING })
            assertEquals(easy.map { it.difficulty.level }.sorted(), easy.map { it.difficulty.level })
            val hard = set(Level.ANALYSIS, Level.TRANSFER).questions
            assertTrue(hard.map { it.difficulty.level }.all { it >= Level.ANALYSIS })
        }

    @Test
    fun learningModeMixesTheKinds() =
        runTest {
            val kinds = set(Level.RECALL, Level.ANALYSIS, TestMode.LEARN).questions.map { it.type }
            // No kind comes twice running while another is still waiting.
            val waiting = kinds.indices.drop(1).filter { at -> kinds[at] == kinds[at - 1] }
            assertTrue(waiting.all { at -> kinds.drop(at).all { it == kinds[at] } })
        }

    @Test
    fun theLevelMovesWithRecentResults() {
        val config = TestConfig(emptyList(), 1, emptySet(), from = Level.UNDERSTANDING, to = Level.ANALYSIS)
        assertEquals(Level.APPLICATION, config.adjusted(listOf(0.9, 1.0)).from)
        assertEquals(Level.RECALL, config.adjusted(listOf(0.9, 0.2, 0.3)).from)
        assertEquals(config, config.adjusted(listOf(0.9)))
        assertEquals(config, config.adjusted(listOf(0.9, 0.5)))
    }
}
