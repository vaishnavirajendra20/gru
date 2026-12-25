package com.gru.app.core.assessment

import com.gru.app.core.model.AssessmentJson
import com.gru.app.core.model.MemoryCandidate
import com.gru.app.core.model.MemoryCategory
import com.gru.app.core.model.MistakeKind
import com.gru.app.core.model.Provenance
import com.gru.app.core.model.TestAttempt
import com.gru.app.core.model.TestPaper
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/** What one marked answer shows about one idea, for the learning record of Stage 10. */
data class ConceptMasteryEvidence(
    val concept: String,
    val share: Double,
    val helpUsed: Boolean,
    val testId: String,
    val attemptId: String,
    val at: Long,
)

private const val CONCEPTS_PER_QUESTION = 3

fun evidenceOf(
    test: TestPaper,
    attempt: TestAttempt,
): List<ConceptMasteryEvidence> {
    val at = attempt.submittedAt ?: return emptyList()
    return attempt.evaluations.filter { it.outOf > 0 && !it.needsReview }.flatMap { evaluation ->
        val question = test.questions.firstOrNull { it.id == evaluation.questionId } ?: return@flatMap emptyList()
        val helped = attempt.answers.any { it.questionId == question.id && (it.helpUsed || it.revealed) }
        question.concepts.take(CONCEPTS_PER_QUESTION).map {
            ConceptMasteryEvidence(it, evaluation.marks.toDouble() / evaluation.outOf, helped, test.id, attempt.id, at)
        }
    }
}

private const val SEEN = 0.6f
private const val SEEN_WITH_HELP = 0.4f

/**
 * Wrong statements and slips worth remembering. Only marking that was sure is used; what was merely left out is in the
 * Testbook and is not a misconception.
 */
fun memoriesOf(
    test: TestPaper,
    attempt: TestAttempt,
): List<MemoryCandidate> =
    attempt.evaluations.filterNot { it.needsReview }.flatMap { evaluation ->
        val question = test.questions.firstOrNull { it.id == evaluation.questionId } ?: return@flatMap emptyList()
        val helped = attempt.answers.any { it.questionId == question.id && it.helpUsed }
        val about = question.concepts.firstOrNull() ?: return@flatMap emptyList()
        evaluation.mistakes
            .filter { it.kind != MistakeKind.MISSING && it.kind != MistakeKind.NOT_ANSWERED }
            .distinctBy { it.kind }
            .map { mistake ->
                val kind =
                    mistake.kind.name
                        .lowercase()
                        .replace('_', ' ')
                MemoryCandidate(
                    MemoryCategory.MISTAKE,
                    "$about: $kind",
                    "$kind in a question about $about",
                    Provenance.OBSERVED,
                    if (helped) SEEN_WITH_HELP else SEEN,
                    "A marked answer in the test \"${test.title}\"" + if (helped) ", with help" else "",
                    question.sources.firstOrNull()?.documentId,
                )
            }
    }

/** The saved tests with everything done in them, as one text file the student can keep and load again (T7.9.3). */
object TestbookBackup {
    private const val FORMAT = 1

    fun write(tests: List<Pair<TestPaper, List<TestAttempt>>>): String =
        buildJsonObject {
            put("gruTestbook", FORMAT)
            put(
                "tests",
                JsonArray(
                    tests.map { (test, attempts) ->
                        buildJsonObject {
                            put("id", test.id)
                            put("title", test.title)
                            put("createdAt", test.createdAt)
                            put("config", AssessmentJson.write(test.config))
                            put("questions", texts(test.questions.map { AssessmentJson.write(it) }))
                            put("attempts", JsonArray(attempts.map(::attempt)))
                        }
                    },
                ),
            )
        }.toString()

    private fun texts(values: List<String>) = JsonArray(values.map(::JsonPrimitive))

    private fun attempt(attempt: TestAttempt) =
        buildJsonObject {
            put("id", attempt.id)
            put("startedAt", attempt.startedAt)
            attempt.submittedAt?.let { put("submittedAt", it) }
            put("flags", AssessmentJson.write(attempt.flags))
            put("answers", texts(attempt.answers.map { AssessmentJson.write(it) }))
            put("evaluations", texts(attempt.evaluations.map { AssessmentJson.write(it) }))
        }

    private fun JsonObject.text(name: String) = getValue(name).jsonPrimitive.content

    private fun JsonObject.texts(name: String) = getValue(name).jsonArray.map { it.jsonPrimitive.content }

    private fun JsonObject.number(name: String) = get(name)?.jsonPrimitive?.longOrNull

    /** Null when [text] is not a backup this version reads. Nothing is taken from a file that is only partly good. */
    fun read(text: String): List<Pair<TestPaper, List<TestAttempt>>>? =
        runCatching {
            val root = Json.parseToJsonElement(text).jsonObject
            require(root.number("gruTestbook") == FORMAT.toLong())
            root.getValue("tests").jsonArray.map { element ->
                val test = element.jsonObject
                val paper =
                    TestPaper(
                        test.text("id"),
                        test.text("title"),
                        AssessmentJson.config(test.text("config")),
                        test.texts("questions").map(AssessmentJson::question),
                        test.number("createdAt") ?: 0,
                    )
                paper to
                    test.getValue("attempts").jsonArray.map {
                        val attempt = it.jsonObject
                        TestAttempt(
                            attempt.text("id"),
                            paper.id,
                            attempt.number("startedAt") ?: 0,
                            attempt.number("submittedAt"),
                            attempt.texts("answers").map(AssessmentJson::answer),
                            AssessmentJson.flags(attempt.text("flags")),
                            attempt.texts("evaluations").map(AssessmentJson::evaluation),
                        )
                    }
            }
        }.getOrNull()
}
