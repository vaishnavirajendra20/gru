package com.gru.app.core.database

import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.model.Difficulty
import com.gru.app.core.model.Evaluation
import com.gru.app.core.model.IntegrityEvent
import com.gru.app.core.model.IntegrityFlag
import com.gru.app.core.model.Level
import com.gru.app.core.model.Mistake
import com.gru.app.core.model.MistakeKind
import com.gru.app.core.model.PointResult
import com.gru.app.core.model.Question
import com.gru.app.core.model.QuestionSource
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.Rubric
import com.gru.app.core.model.RubricPoint
import com.gru.app.core.model.TestAnswer
import com.gru.app.core.model.TestAttempt
import com.gru.app.core.model.TestConfig
import com.gru.app.core.model.TestPaper
import com.gru.app.core.model.TestSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class TestStoreTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.cacheDir, "tests-${System.nanoTime()}.db")

    private val question =
        Question(
            "q1",
            QuestionType.MCQ,
            "What is inertia?",
            Rubric(listOf(RubricPoint("resists change", 1)), listOf("needs a force to keep moving")),
            "Resistance to change in motion",
            listOf(QuestionSource("doc", "Mechanics", 2, "Inertia is the tendency to resist changes in motion.")),
            Difficulty(Level.RECALL),
            options = listOf("a", "b", "c", "d"),
            correct = 1,
        )

    @Test
    fun aTestItsAnswersAndItsMarkingComeBackAsTheyWentIn() =
        runBlocking {
            val config = TestConfig(listOf(TestSource("doc", 1, 3)), 1, setOf(QuestionType.MCQ), minutes = 10)
            val paper = TestPaper("t1", "Quick quiz", config, listOf(question), 5)
            val answer = TestAnswer("q1", choice = 1, millis = 1200)
            val marking =
                Evaluation(
                    "q1",
                    1,
                    1,
                    listOf(PointResult("resists change", 1, 1, "resists")),
                    listOf(Mistake(MistakeKind.MISSING, "note")),
                    0.9f,
                    false,
                    "Right.",
                )
            val flags = listOf(IntegrityFlag(IntegrityEvent.LEFT_APP, 7))
            var database = GruDatabase.open(context, file)
            var store = RoomTestStore(database.tests(), database.testAttempts())
            store.add(paper)
            store.save(TestAttempt("a1", "t1", 6, flags = flags))
            store.saveAnswer("a1", answer)
            store.saveEvaluation("a1", marking)
            database.close()

            database = GruDatabase.open(context, file)
            store = RoomTestStore(database.tests(), database.testAttempts())
            assertEquals(paper, store.test("t1"))
            val attempt = store.attempts("t1").single()
            assertEquals(listOf(answer), attempt.answers)
            assertEquals(listOf(marking), attempt.evaluations)
            assertEquals(flags, attempt.flags)

            store.deleteTest("t1")
            assertNull(store.attempt("a1"))
            // A copy kept before the deletion brings everything back.
            store.restore(paper, listOf(attempt))
            assertEquals(listOf(attempt), store.attempts("t1"))
            database.close()
            file.delete()
            Unit
        }
}
