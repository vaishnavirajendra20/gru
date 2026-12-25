package com.gru.app.benchmark

import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.ai.litert.LiteRtLanguageModelProvider
import com.gru.app.core.assessment.Classmate
import com.gru.app.core.assessment.Compare
import com.gru.app.core.assessment.Explain
import com.gru.app.core.assessment.FormulaMcq
import com.gru.app.core.assessment.FormulaProblem
import com.gru.app.core.assessment.Labelling
import com.gru.app.core.assessment.ModelMcq
import com.gru.app.core.assessment.ModelOpen
import com.gru.app.core.assessment.ModelScenario
import com.gru.app.core.assessment.QuestionMaker
import com.gru.app.core.assessment.ReasonShort
import com.gru.app.core.assessment.Slot
import com.gru.app.core.assessment.TermDefinition
import com.gru.app.core.assessment.TermMcq
import com.gru.app.core.assessment.TrueFalse
import com.gru.app.core.common.AndroidDispatchers
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.Level
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.SearchHit
import com.gru.app.core.reliability.PromptRunner
import com.gru.app.core.reliability.StructuredGenerator
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

private const val TAG = "QUESTION"
private const val WINDOW = 2048

/**
 * Stage 7: every way of writing a question, on every passage of `datasets/question-generation`, with the real model
 * where it is used. Run by `tools/eval_questions.py`; skipped without the model under /data/local/tmp.
 */
class QuestionSuiteTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val language = File("/data/local/tmp/gru-model.litertlm")
    private val provider = LiteRtLanguageModelProvider(instrumentation.targetContext.cacheDir, AndroidDispatchers())
    private val generator = StructuredGenerator(PromptRunner(provider))

    private val makers: List<Pair<String, QuestionMaker>> =
        listOf(
            "model-mcq" to ModelMcq(generator),
            "model-short" to ModelOpen(generator, QuestionType.SHORT, "a short-answer question about a reason or a relationship"),
            "model-long" to ModelOpen(generator, QuestionType.LONG, "a long-answer question that needs several points"),
            "model-compare" to ModelOpen(generator, QuestionType.COMPARE, "a question that compares or contrasts two things"),
            "model-scenario" to ModelScenario(generator),
            "rule-term-mcq" to TermMcq(),
            "rule-formula-mcq" to FormulaMcq(),
            "rule-true-false" to TrueFalse(),
            "rule-definition" to TermDefinition(),
            "rule-reason" to ReasonShort(),
            "rule-explain" to Explain(),
            "rule-compare" to Compare(),
            "rule-problem" to FormulaProblem(),
            "rule-parts" to Labelling(),
            "rule-classmate" to Classmate(),
        )

    @Test
    fun generate() {
        assumeTrue("model not pushed", language.canRead())
        val passages =
            instrumentation.context.assets
                .open("question-generation/v1/passages.jsonl")
                .bufferedReader()
                .readLines()
                .filter { it.isNotBlank() }
                .map(::JSONObject)
        val hits =
            passages.mapIndexed { index, case ->
                val chunk =
                    DocumentChunk("doc", index + 1, index, case.getJSONObject("constraints").getString("subject"), case.getString("source"))
                SearchHit("Dataset", chunk, "", 1.0)
            }
        runBlocking {
            val asset = ModelCatalogue.models.map { it.asset }.first { it.purpose == ModelPurpose.LANGUAGE }
            check(provider.load(asset, language, LoadConfig(contextLength = WINDOW)) is AppResult.Ok)
            passages.forEachIndexed { index, case ->
                val sameSubject = hits.filter { it.chunk.heading == hits[index].chunk.heading }
                // The subject name is not a topic, so it is taken off the passage being asked about.
                val evidence = hits[index].copy(chunk = hits[index].chunk.copy(heading = null))
                makers.forEach { (name, maker) ->
                    val start = System.currentTimeMillis()
                    val made = maker.make(Slot(evidence, sameSubject, Level.UNDERSTANDING, index))
                    val out = JSONObject().put("id", case.getString("id")).put("maker", name)
                    out.put("ms", System.currentTimeMillis() - start).put("made", made != null)
                    if (made != null) {
                        out.put("text", made.text).put("options", JSONArray(made.options)).put("correct", made.correct)
                        out.put("points", JSONArray(made.rubric.points.map { it.text })).put("quote", made.sources.first().quote)
                    }
                    println("$TAG $out")
                }
            }
            provider.unload()
        }
    }
}
