package com.gru.app.benchmark

import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.ai.litert.LiteRtLanguageModelProvider
import com.gru.app.core.assessment.Grader
import com.gru.app.core.assessment.ModelJudge
import com.gru.app.core.assessment.PointJudge
import com.gru.app.core.common.AndroidDispatchers
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.Difficulty
import com.gru.app.core.model.Level
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.model.Question
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.Rubric
import com.gru.app.core.model.RubricPoint
import com.gru.app.core.model.TestAnswer
import com.gru.app.core.reliability.PromptRunner
import com.gru.app.core.reliability.StructuredGenerator
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

private const val TAG = "GRADE"
private const val WINDOW = 2048
private const val REPEATS = 2

/**
 * Stage 7: the marking with the real model on `datasets/grading`: the marks as the app would give them, the model's
 * own verdict on every point, and the whole marking done twice to see that it comes out the same.
 */
class GradingSuiteTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val language = File("/data/local/tmp/gru-model.litertlm")
    private val provider = LiteRtLanguageModelProvider(instrumentation.targetContext.cacheDir, AndroidDispatchers())
    private val judge = ModelJudge(StructuredGenerator(PromptRunner(provider)))

    private fun question(case: JSONObject): Question {
        val asked = case.getJSONObject("question")
        val rubric = case.getJSONObject("rubric")
        val points =
            rubric.getJSONArray("points").let { all ->
                List(all.length()) {
                    val point = all.getJSONObject(it)
                    RubricPoint(point.getString("text"), point.getInt("marks"), point.getBoolean("required"))
                }
            }
        val errors = rubric.getJSONArray("commonErrors")
        return Question(
            "q",
            QuestionType.valueOf(asked.getString("type")),
            asked.getString("text"),
            Rubric(points, List(errors.length()) { errors.getString(it) }),
            points.joinToString("\n") { it.text },
            emptyList(),
            Difficulty(Level.UNDERSTANDING),
        )
    }

    @Test
    fun mark() {
        assumeTrue("model not pushed", language.canRead())
        val cases =
            instrumentation.context.assets
                .open("grading/v1/answers.jsonl")
                .bufferedReader()
                .readLines()
                .filter { it.isNotBlank() }
                .map(::JSONObject)
        runBlocking {
            val asset = ModelCatalogue.models.map { it.asset }.first { it.purpose == ModelPurpose.LANGUAGE }
            check(provider.load(asset, language, LoadConfig(contextLength = WINDOW)) is AppResult.Ok)
            repeat(REPEATS) { run ->
                cases.forEach { case ->
                    val question = question(case)
                    val said = case.getString("studentAnswer")
                    val verdicts = JSONArray()
                    val recording =
                        PointJudge { asked, point, answer ->
                            judge.judge(asked, point, answer).also {
                                verdicts.put(JSONObject().put("point", point).put("met", it?.met).put("quote", it?.quote))
                            }
                        }
                    val start = System.currentTimeMillis()
                    val marked = Grader(recording).grade(question, TestAnswer("q", said))
                    val out = JSONObject().put("id", case.getString("id")).put("kind", case.getString("kind")).put("run", run)
                    out.put("expected", case.getInt("humanMarks")).put("marks", marked.marks).put("outOf", marked.outOf)
                    out.put("review", marked.needsReview).put("confidence", marked.confidence.toDouble())
                    out.put("ms", System.currentTimeMillis() - start).put("asked", verdicts)
                    // The model on its own, on every point, once.
                    if (run == 0 && said.isNotBlank()) {
                        val alone = question.rubric.points.map { judge.judge(question.text, it.text, said)?.met == true }
                        out.put(
                            "alone",
                            question.rubric.points.indices
                                .sumOf { if (alone[it]) question.rubric.points[it].marks else 0 },
                        )
                    }
                    println("$TAG $out")
                }
            }
            provider.unload()
        }
    }
}
