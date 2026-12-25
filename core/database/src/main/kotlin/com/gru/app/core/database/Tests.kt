package com.gru.app.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.gru.app.core.model.AssessmentJson
import com.gru.app.core.model.Evaluation
import com.gru.app.core.model.TestAnswer
import com.gru.app.core.model.TestAttempt
import com.gru.app.core.model.TestPaper

// Tests are not tied to documents by a key: a saved test and its marking outlive the file it came from.
@Entity(tableName = "test")
internal data class TestEntity(
    @PrimaryKey val id: String,
    val title: String,
    val createdAt: Long,
    val config: String,
)

@Entity(
    tableName = "test_question",
    primaryKeys = ["testId", "position"],
    foreignKeys = [ForeignKey(TestEntity::class, ["id"], ["testId"], onDelete = ForeignKey.CASCADE)],
)
internal data class TestQuestionEntity(
    val testId: String,
    val position: Int,
    val body: String,
)

@Entity(
    tableName = "test_attempt",
    indices = [Index("testId")],
    foreignKeys = [ForeignKey(TestEntity::class, ["id"], ["testId"], onDelete = ForeignKey.CASCADE)],
)
internal data class TestAttemptEntity(
    @PrimaryKey val id: String,
    val testId: String,
    val startedAt: Long,
    val submittedAt: Long?,
    val flags: String,
)

@Entity(
    tableName = "test_answer",
    primaryKeys = ["attemptId", "questionId"],
    foreignKeys = [ForeignKey(TestAttemptEntity::class, ["id"], ["attemptId"], onDelete = ForeignKey.CASCADE)],
)
internal data class TestAnswerEntity(
    val attemptId: String,
    val questionId: String,
    val body: String,
)

@Entity(
    tableName = "test_evaluation",
    primaryKeys = ["attemptId", "questionId"],
    foreignKeys = [ForeignKey(TestAttemptEntity::class, ["id"], ["attemptId"], onDelete = ForeignKey.CASCADE)],
)
internal data class TestEvaluationEntity(
    val attemptId: String,
    val questionId: String,
    val body: String,
)

@Dao
internal interface TestDao {
    @Insert
    suspend fun add(test: TestEntity)

    @Insert
    suspend fun add(questions: List<TestQuestionEntity>)

    @Query("SELECT * FROM test ORDER BY createdAt DESC, id")
    suspend fun tests(): List<TestEntity>

    @Query("SELECT * FROM test WHERE id = :id")
    suspend fun test(id: String): TestEntity?

    @Query("SELECT * FROM test_question WHERE testId = :testId ORDER BY position")
    suspend fun questions(testId: String): List<TestQuestionEntity>

    @Query("DELETE FROM test WHERE id = :id")
    suspend fun delete(id: String)

    @Transaction
    suspend fun save(
        test: TestEntity,
        questions: List<TestQuestionEntity>,
    ) {
        add(test)
        add(questions)
    }
}

@Dao
internal interface TestAttemptDao {
    @Upsert
    suspend fun save(attempt: TestAttemptEntity)

    @Upsert
    suspend fun save(answer: TestAnswerEntity)

    @Upsert
    suspend fun save(evaluation: TestEvaluationEntity)

    @Query("SELECT * FROM test_attempt WHERE testId = :testId ORDER BY startedAt, id")
    suspend fun of(testId: String): List<TestAttemptEntity>

    @Query("SELECT * FROM test_attempt WHERE id = :id")
    suspend fun attempt(id: String): TestAttemptEntity?

    @Query("SELECT * FROM test_answer WHERE attemptId = :attemptId ORDER BY questionId")
    suspend fun answers(attemptId: String): List<TestAnswerEntity>

    @Query("SELECT * FROM test_evaluation WHERE attemptId = :attemptId ORDER BY questionId")
    suspend fun evaluations(attemptId: String): List<TestEvaluationEntity>

    @Query("DELETE FROM test_attempt WHERE id = :id")
    suspend fun delete(id: String)
}

/** Saved tests, what was answered and how it was marked: the Testbook's storage (T7.9.1). */
interface TestStore {
    suspend fun add(test: TestPaper)

    suspend fun tests(): List<TestPaper>

    suspend fun test(id: String): TestPaper?

    suspend fun deleteTest(id: String)

    /** The attempt itself and its flags; answers and marking are saved one by one. */
    suspend fun save(attempt: TestAttempt)

    suspend fun saveAnswer(
        attemptId: String,
        answer: TestAnswer,
    )

    suspend fun saveEvaluation(
        attemptId: String,
        evaluation: Evaluation,
    )

    suspend fun attempts(testId: String): List<TestAttempt>

    suspend fun attempt(id: String): TestAttempt?

    suspend fun deleteAttempt(id: String)

    companion object {
        fun open(context: Context): TestStore {
            val database = GruDatabase.shared(context)
            return RoomTestStore(database.tests(), database.testAttempts())
        }
    }
}

/** Puts back a test with everything done in it, as a saved copy holds it (T7.9.3). */
suspend fun TestStore.restore(
    test: TestPaper,
    attempts: List<TestAttempt>,
) {
    add(test)
    attempts.forEach { attempt ->
        save(attempt)
        attempt.answers.forEach { saveAnswer(attempt.id, it) }
        attempt.evaluations.forEach { saveEvaluation(attempt.id, it) }
    }
}

@Suppress("TooManyFunctions") // one for each thing the Testbook keeps
internal class RoomTestStore(
    private val tests: TestDao,
    private val attempts: TestAttemptDao,
) : TestStore {
    override suspend fun add(test: TestPaper) =
        tests.save(
            TestEntity(test.id, test.title, test.createdAt, AssessmentJson.write(test.config)),
            test.questions.mapIndexed { index, question -> TestQuestionEntity(test.id, index, AssessmentJson.write(question)) },
        )

    override suspend fun tests() = tests.tests().map { it.toModel() }

    override suspend fun test(id: String) = tests.test(id)?.toModel()

    override suspend fun deleteTest(id: String) = tests.delete(id)

    override suspend fun save(attempt: TestAttempt) =
        with(attempt) {
            attempts.save(TestAttemptEntity(id, testId, startedAt, submittedAt, AssessmentJson.write(flags)))
        }

    override suspend fun saveAnswer(
        attemptId: String,
        answer: TestAnswer,
    ) = attempts.save(TestAnswerEntity(attemptId, answer.questionId, AssessmentJson.write(answer)))

    override suspend fun saveEvaluation(
        attemptId: String,
        evaluation: Evaluation,
    ) = attempts.save(TestEvaluationEntity(attemptId, evaluation.questionId, AssessmentJson.write(evaluation)))

    override suspend fun attempts(testId: String) = attempts.of(testId).map { it.toModel() }

    override suspend fun attempt(id: String) = attempts.attempt(id)?.toModel()

    override suspend fun deleteAttempt(id: String) = attempts.delete(id)

    private suspend fun TestEntity.toModel() =
        TestPaper(
            id,
            title,
            AssessmentJson.config(config),
            tests.questions(id).map { AssessmentJson.question(it.body) },
            createdAt,
        )

    private suspend fun TestAttemptEntity.toModel() =
        TestAttempt(
            id,
            testId,
            startedAt,
            submittedAt,
            attempts.answers(id).map { AssessmentJson.answer(it.body) },
            AssessmentJson.flags(flags),
            attempts.evaluations(id).map { AssessmentJson.evaluation(it.body) },
        )
}
