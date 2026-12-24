package com.gru.app.core.teaching

import com.gru.app.core.model.Depth
import com.gru.app.core.model.StudyAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PolicyEngineTest {
    @Test
    fun requestsAreSortedByWhatTheyAsk() {
        val expected =
            mapOf(
                "What is inertia?" to TaskType.FACTUAL,
                "Why does ice float?" to TaskType.CONCEPT,
                "Solve 3x + 2 = 11" to TaskType.PROBLEM_SOLVING,
                "How do I balance an equation?" to TaskType.PROCEDURE,
                "I think heavier things fall faster" to TaskType.MISCONCEPTION,
                "What would a 6 marks answer include?" to TaskType.EXAM_HELP,
                "Quiz me on cells" to TaskType.REVISION,
                "How should I study for physics?" to TaskType.META_LEARNING,
            )
        for ((text, type) in expected) assertEquals(text, type, TaskClassifier.classify(StudyAction.ASK, text))
        assertEquals(TaskType.CONCEPT, TaskClassifier.classify(StudyAction.EXPLAIN, null))
    }

    @Test
    fun anAnswerAskedForOutrightIsNeverWithheld() {
        for (mode in TeachingMode.entries) {
            for (task in TaskType.entries) {
                for (asked in listOf("Just tell me", "give me the answer", "Show me the full solution please")) {
                    assertTrue("$mode $task $asked", PolicyEngine.decide(task, mode, asked).mayReveal)
                }
            }
        }
    }

    @Test
    fun quickAnswerAndExplainClearlyNeverHoldBack() {
        for (task in TaskType.entries) {
            assertTrue(PolicyEngine.decide(task, TeachingMode.QUICK_ANSWER, "Solve 2x = 4").mayReveal)
            assertTrue(PolicyEngine.decide(task, TeachingMode.EXPLAIN_CLEARLY, "Solve 2x = 4").mayReveal)
        }
    }

    @Test
    fun practiceDoesNotRevealBeforeItsLevel() {
        for (given in 0..4) {
            val signals = Signals(hintLevel = given)
            val decision = PolicyEngine.decide(TaskType.PROBLEM_SOLVING, TeachingMode.PRACTICE, "Solve it", signals)
            assertFalse("after level $given", decision.mayReveal)
        }
        val last = Signals(hintLevel = 4, failedAttempts = 1)
        assertTrue(PolicyEngine.decide(TaskType.PROBLEM_SOLVING, TeachingMode.PRACTICE, "Solve it", last).mayReveal)
    }

    @Test
    fun aFailedTryRaisesTheHintByOneAndExamPracticeStaysLow() {
        val stuck = Signals(hintLevel = 2, failedAttempts = 1)
        assertEquals(3, PolicyEngine.decide(TaskType.PROBLEM_SOLVING, TeachingMode.LEARN_WITH_ME, "Solve", stuck).hintLevel)
        assertEquals(2, PolicyEngine.decide(TaskType.PROBLEM_SOLVING, TeachingMode.EXAM_PRACTICE, "Solve", stuck).hintLevel)
    }

    @Test
    fun theLevelChangesTheWordingAndIsTheStudentsChoiceFirst() {
        fun guidance(level: Depth?) =
            PolicyEngine.decide(TaskType.CONCEPT, TeachingMode.EXPLAIN_CLEARLY, null, Signals(level = level)).guidance
        assertEquals("", guidance(null))
        assertEquals("Use short sentences and everyday words.", guidance(Depth.BEGINNER))
        assertEquals(Depth.EXAM, estimatedLevel(Depth.EXAM, lean = -3))
        assertEquals(Depth.BEGINNER, estimatedLevel(null, lean = -2))
        assertEquals(Depth.INTERMEDIATE, estimatedLevel(null, lean = 1))
        assertEquals(Depth.ADVANCED, estimatedLevel(null, lean = 2))
        assertEquals(Depth.BEGINNER, stepped(Depth.INTERMEDIATE, deeper = false))
    }

    @Test
    fun theSettingsAreKept() {
        val kept = mutableMapOf<String, String>()
        TeachingSettings(kept::get, kept::set).run {
            choose(TeachingMode.DEEP_DIVE)
            asked(deeper = false)
            asked(deeper = false)
        }
        val again = TeachingSettings(kept::get, kept::set)
        assertEquals(TeachingMode.DEEP_DIVE, again.mode.value)
        assertEquals(Depth.BEGINNER, again.estimate)
    }

    @Test
    fun everyDecisionNamesAStrategyOfTheLibrary() {
        for (mode in TeachingMode.entries) {
            for (task in TaskType.entries) {
                for (level in 0..6) {
                    val decision = PolicyEngine.decide(task, mode, null, Signals(hintLevel = level))
                    assertTrue(decision.strategyId.matches(Regex("[a-z-]+@\\d+\\.\\d+\\.\\d+")))
                }
            }
        }
    }
}
