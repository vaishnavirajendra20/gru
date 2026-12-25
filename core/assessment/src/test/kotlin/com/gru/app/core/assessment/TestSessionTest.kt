package com.gru.app.core.assessment

import com.gru.app.core.model.IntegrityEvent
import com.gru.app.core.model.Question
import com.gru.app.core.model.TestAttempt
import com.gru.app.core.model.TestConfig
import com.gru.app.core.model.TestMode
import com.gru.app.core.model.TestPaper
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TestSessionTest {
    private lateinit var question: Question

    private suspend fun session(
        mode: TestMode,
        minutes: Int? = 1,
    ): TestSession {
        question = TermDefinition().make(slot(INERTIA))!!.copy(id = "q1")
        val config = TestConfig(emptyList(), 1, emptySet(), mode, minutes = minutes)
        return TestSession(TestPaper("t", "Test", config, listOf(question), 0), TestAttempt("a", "t", 1000))
    }

    private fun typed(text: String) = AnswerInput(InputMethod.TYPED, text)

    @Test
    fun answersKeepTheirTimeAndNothingChangesAfterSubmitting() =
        runTest {
            val one = session(TestMode.PRACTICE).enter(question, typed("Resists"), 3000).enter(question, typed("Resists change"), 7000)
            assertEquals("Resists change", one.answer("q1").text)
            assertEquals(6000, one.answer("q1").millis)
            val done = one.submit(8000)
            assertEquals(done, done.enter(question, typed("other"), 9000))
            assertTrue(done.mayShowKey("q1"))
            assertEquals(55_000L, one.millisLeft(6000))
        }

    @Test
    fun recognisedTextIsNotSavedUntilConfirmed() =
        runTest {
            val start = session(TestMode.PRACTICE)
            val read = AnswerInput(InputMethod.VOICE, "resists change")
            assertEquals(start, start.enter(question, read, 2000))
            assertEquals("resists change", start.enter(question, read.copy(confirmed = true), 2000).answer("q1").text)
        }

    @Test
    fun anExamHidesTheKeyAndNotesWhatItSees() =
        runTest {
            val exam =
                session(TestMode.EXAM)
                    .reveal("q1", 2000)
                    .enter(question, typed("x".repeat(100)), 3000)
                    .note(IntegrityEvent.LEFT_APP, 4000)
                    .note(IntegrityEvent.LEFT_APP, 4500)
            assertFalse(exam.mayShowKey("q1"))
            assertEquals(
                listOf(IntegrityEvent.HELP_ASKED, IntegrityEvent.LARGE_PASTE, IntegrityEvent.LEFT_APP),
                exam.attempt.flags.map { it.event },
            )
            val learn = session(TestMode.LEARN).reveal("q1", 2000).note(IntegrityEvent.LEFT_APP, 3000)
            assertTrue(learn.mayShowKey("q1") && learn.answer("q1").helpUsed)
            assertTrue(learn.attempt.flags.isEmpty())
            assertNull(learn.millisLeft(3000))
        }
}
