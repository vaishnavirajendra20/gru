package com.gru.app.core.teaching

import com.gru.app.core.aiapi.FakeLanguageModelProvider
import com.gru.app.core.database.AttemptStore
import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.HelpMove
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.model.SourceRef
import com.gru.app.core.model.StudentAttempt
import com.gru.app.core.model.StudyAction
import com.gru.app.core.reliability.PromptRunner
import com.gru.app.core.reliability.ReliabilityMetrics
import com.gru.app.core.reliability.StructuredGenerator
import com.gru.app.core.retrieval.GroundedAnswerer
import com.gru.app.core.retrieval.GroundedResult
import com.gru.app.core.retrieval.Retrieval
import com.gru.app.core.retrieval.Route
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class Kept : AttemptStore {
    val all = linkedMapOf<String, StudentAttempt>()

    override suspend fun find(
        documentId: String,
        problem: String,
    ) = all[problem]

    override suspend fun latest(documentId: String) = all.values.lastOrNull()

    override suspend fun all() = all.values.toList()

    override suspend fun save(attempt: StudentAttempt) {
        all[attempt.problem] = attempt
    }
}

private val DIRECT = GroundedResult.NoHistory

private fun emptyAnswerer() =
    GroundedAnswerer(
        { _, _ -> Retrieval(Route.CONCEPT, emptyList()) },
        StructuredGenerator(PromptRunner(FakeLanguageModelProvider())),
        { "fake" },
        ReliabilityMetrics(),
    )

class TutorHandlerTest {
    private val kept = Kept()

    // With nothing retrieved the model is never asked, so this covers the rules alone.
    private val tutor =
        TutorHandler(
            { flowOf(ActionEvent.Done(DIRECT)) },
            emptyAnswerer(),
            kept,
            { _, _ -> emptyList() },
        )

    private suspend fun ask(
        question: String,
        mode: TeachingMode = TeachingMode.LEARN_WITH_ME,
        help: HelpMove? = null,
    ): GroundedResult {
        val request =
            ActionRequest(
                StudyAction.ASK,
                SourceRef("doc", "Algebra", 1, emptyList()),
                "",
                "",
                teachingMode = mode.id,
                question = question,
                help = help,
            )
        val last = tutor.handle(ActionContext(request, RetrievalScope.LIBRARY)).last()
        return (last as ActionEvent.Done).result
    }

    private fun GroundedResult.level() = (this as GroundedResult.Guided).level

    @Test
    fun checkingTheStudentsOwnWritingKeepsNothingAgainstAFile() =
        runTest {
            val request =
                ActionRequest(
                    StudyAction.ASK,
                    SourceRef("notebook", "Notes", 1, emptyList()),
                    "",
                    "",
                    preferences = mapOf(OWN_WRITING to "true"),
                    question = "Solve 2x+3=7",
                    help = HelpMove.CHECK,
                    tried = "2x=4\nx=3",
                )

            val result = (tutor.handle(ActionContext(request, RetrievalScope.LIBRARY)).last() as ActionEvent.Done).result

            assertEquals("x=3", (result as GroundedResult.Diagnosed).finding?.location)
            assertNull(kept.latest(""))
            assertNull(kept.latest("notebook"))
        }

    @Test
    fun aBareNumberIsCheckedAsTheAnswer() =
        runTest {
            ask("Solve 2x + 3 = 11")
            val request =
                ActionRequest(
                    StudyAction.ASK,
                    SourceRef("doc", "Algebra", 1, emptyList()),
                    "",
                    "",
                    teachingMode = TeachingMode.LEARN_WITH_ME.id,
                    question = "Solve 2x + 3 = 11",
                    help = HelpMove.CHECK,
                    tried = "4",
                )
            val result = (tutor.handle(ActionContext(request, RetrievalScope.LIBRARY)).last() as ActionEvent.Done).result
            assertTrue("That is right" in (result as GroundedResult.Guided).text)
        }

    @Test
    fun aFactualQuestionAndADirectModeAreAnsweredAtOnce() =
        runTest {
            assertEquals(DIRECT, ask("What is inertia?"))
            assertEquals(DIRECT, ask("Solve 2x + 6 = 14", TeachingMode.EXPLAIN_CLEARLY))
        }

    @Test
    fun hintsClimbOneAtATimeAndNeverRepeat() =
        runTest {
            val first = ask("Solve 2x + 6 = 14")
            val second = ask("Solve 2x + 6 = 14", help = HelpMove.NEXT)
            val third = ask("Solve 2x + 6 = 14", help = HelpMove.STUCK)

            assertEquals(listOf(1, 2, 3), listOf(first, second, third).map { it.level() })
            assertNotEquals((second as GroundedResult.Guided).text, (third as GroundedResult.Guided).text)
        }

    @Test
    fun aWrongLineOfWorkingIsPointedOutExactly() =
        runTest {
            ask("Solve 2x + 6 = 14")
            val request =
                ActionRequest(
                    StudyAction.ASK,
                    SourceRef("doc", "Algebra", 1, emptyList()),
                    "",
                    "",
                    teachingMode = TeachingMode.LEARN_WITH_ME.id,
                    question = "Solve 2x + 6 = 14",
                    help = HelpMove.CHECK,
                    tried = "2x = 8\nx = 5",
                )
            val made = (tutor.handle(ActionContext(request, RetrievalScope.LIBRARY)).last() as ActionEvent.Done).result
            assertEquals("x = 5", (made as GroundedResult.Diagnosed).finding?.location)
        }

    @Test
    fun theStudentCanAlwaysHaveTheSolution() =
        runTest {
            ask("Solve 2x + 6 = 14", TeachingMode.EXAM_PRACTICE)
            // Nothing in the files, but the answer can be calculated: it is given, with no made-up working.
            val asked = ask("just tell me", TeachingMode.EXAM_PRACTICE) as GroundedResult.Guided
            assertEquals("x = 4", asked.checked)
        }

    @Test
    fun examPracticeStopsHintingAfterTheSecond() =
        runTest {
            val problem = "Solve 2x + 6 = 14"
            val levels = List(4) { ask(problem, TeachingMode.EXAM_PRACTICE, HelpMove.NEXT).level() }
            assertEquals(listOf(1, 2, 2, 2), levels)
        }
}
