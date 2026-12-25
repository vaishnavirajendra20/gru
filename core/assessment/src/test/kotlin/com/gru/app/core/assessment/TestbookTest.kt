package com.gru.app.core.assessment

import com.gru.app.core.model.Evaluation
import com.gru.app.core.model.Mistake
import com.gru.app.core.model.MistakeKind
import com.gru.app.core.model.TestAnswer
import com.gru.app.core.model.TestAttempt
import com.gru.app.core.model.TestConfig
import com.gru.app.core.model.TestPaper
import com.gru.app.core.model.TestSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TestbookTest {
    private suspend fun saved(needsReview: Boolean = false): Pair<TestPaper, TestAttempt> {
        val question = TermDefinition().make(slot(INERTIA))!!.copy(id = "q1")
        val config = TestConfig(listOf(TestSource("doc")), 1, setOf(question.type))
        val paper = TestPaper("t", "Test", config, listOf(question), 1)
        val mistakes = listOf(Mistake(MistakeKind.CONTRADICTION, "note"), Mistake(MistakeKind.MISSING, "gap"))
        val marking = Evaluation("q1", 0, 1, emptyList(), mistakes, 0.8f, needsReview, "feedback")
        val answer = TestAnswer("q1", "It changes.", helpUsed = true)
        return paper to TestAttempt("a", "t", 2, 3, listOf(answer), emptyList(), listOf(marking))
    }

    @Test
    fun aBackupReadsBackAsItWasWritten() =
        runTest {
            val (paper, attempt) = saved()
            val backup = TestbookBackup.write(listOf(paper to listOf(attempt)))
            assertEquals(listOf(paper to listOf(attempt)), TestbookBackup.read(backup))
            assertNull(TestbookBackup.read("{}"))
            assertNull(TestbookBackup.read(backup.dropLast(20)))
        }

    @Test
    fun onlySureMarkingBecomesEvidenceAndHelpIsKeptWithIt() =
        runTest {
            val (paper, attempt) = saved()
            val evidence = evidenceOf(paper, attempt)
            assertTrue(evidence.isNotEmpty() && evidence.all { it.helpUsed && it.share == 0.0 })
            val memory = memoriesOf(paper, attempt).single()
            assertTrue("with help" in memory.source)
            val (unsure, attemptUnsure) = saved(needsReview = true)
            assertTrue(evidenceOf(unsure, attemptUnsure).isEmpty() && memoriesOf(unsure, attemptUnsure).isEmpty())
        }
}
