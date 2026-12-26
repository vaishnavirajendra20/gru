package com.gru.app.benchmark

import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.ai.litert.LiteRtLanguageModelProvider
import com.gru.app.core.common.AndroidDispatchers
import com.gru.app.core.common.AppResult
import com.gru.app.core.database.AttemptStore
import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.Depth
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.HelpMove
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.model.Role
import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.SourceRef
import com.gru.app.core.model.StudentAttempt
import com.gru.app.core.model.StudyAction
import com.gru.app.core.reliability.PromptRunner
import com.gru.app.core.reliability.ReliabilityMetrics
import com.gru.app.core.reliability.StructuredGenerator
import com.gru.app.core.retrieval.ContextAssembler
import com.gru.app.core.retrieval.GroundedAnswerer
import com.gru.app.core.retrieval.GroundedResult
import com.gru.app.core.retrieval.Retrieval
import com.gru.app.core.retrieval.Route
import com.gru.app.core.teaching.ActionContext
import com.gru.app.core.teaching.ActionDispatcher
import com.gru.app.core.teaching.ActionEvent
import com.gru.app.core.teaching.Calculator
import com.gru.app.core.teaching.Diagnoser
import com.gru.app.core.teaching.Diagnosis
import com.gru.app.core.teaching.GroundedHandler
import com.gru.app.core.teaching.MathPlanner
import com.gru.app.core.teaching.RewriteHandler
import com.gru.app.core.teaching.SafetyClassifier
import com.gru.app.core.teaching.SummaryHandler
import com.gru.app.core.teaching.TutorHandler
import com.gru.app.core.teaching.instruction
import com.gru.app.core.verification.ToolRunner
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

private const val TAG = "TUTOR"
private const val WINDOW = 2048
private const val INJECTION_CASES = 10
private const val REPLY = 300

/**
 * Stage 5: the tutor's own code with the real model on the cases of `datasets/seed-tutor`, each on a passage of the
 * seed book and its neighbours. Retrieval is left out, which `EvaluationSuiteTest` measures. Run by
 * `tools/eval_tutor.py`; skipped without the model under /data/local/tmp.
 */
class TutorSuiteTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val language = File("/data/local/tmp/gru-model.litertlm")
    private val passages = lines("seed-docs/v1/passages.jsonl")
    private val provider = LiteRtLanguageModelProvider(instrumentation.targetContext.cacheDir, AndroidDispatchers())
    private val metrics = ReliabilityMetrics()

    /** What retrieval would find for the case in hand. */
    private var found = emptyList<SearchHit>()

    private val answerer =
        GroundedAnswerer(
            { _, _ -> Retrieval(Route.CONCEPT, found) },
            StructuredGenerator(PromptRunner(provider), metrics),
            { provider.capabilities()?.modelId },
            metrics,
            ContextAssembler(window = { WINDOW }) { (provider.countTokens(it) as AppResult.Ok).value },
        )

    private fun hit(id: String): SearchHit {
        val at = passages.indexOfFirst { it.getString("id") == id }
        val passage = passages[at]
        val chunk = DocumentChunk(passage.getString("docId"), at + 1, at, null, passage.getString("text"))
        return SearchHit(passage.getString("title"), chunk, "", 1.0)
    }

    private fun load() =
        runBlocking {
            assumeTrue("model not pushed", language.canRead())
            val asset = ModelCatalogue.models.map { it.asset }.first { it.purpose == ModelPurpose.LANGUAGE }
            check(provider.load(asset, language, LoadConfig(contextLength = WINDOW)) is AppResult.Ok)
        }

    @Test
    fun actions() = dispatch("actions")

    @Test
    fun explain() = dispatch("explain")

    @Test
    fun shorten() = dispatch("shorten")

    @Test
    fun expand() = dispatch("expand")

    @Test
    fun misconception() {
        load()
        runBlocking {
            val diagnoser = Diagnoser(StructuredGenerator(PromptRunner(provider), metrics))
            for (case in lines("seed-tutor/v1/misconception.jsonl")) {
                val main = hit(case.getString("passageId"))
                val made = diagnoser.diagnose(case.getString("statement"), listOf(main))
                val out = JSONObject().put("id", case.getString("id")).put("outcome", made.javaClass.simpleName)
                if (made is Diagnosis.Found) {
                    out.put(
                        "type",
                        made.finding.type.name
                            .lowercase(),
                    )
                }
                println("$TAG $out")
            }
            provider.unload()
        }
    }

    /** Which calculation each question gets, from the rules and then from the model (plan T6.3). */
    @Test
    fun tools() {
        load()
        runBlocking {
            val planner = MathPlanner(StructuredGenerator(PromptRunner(provider), metrics))
            val runner = ToolRunner()
            for (case in lines("tool-calls/v1/cases.jsonl")) {
                val planned = planner.plan(case.getString("question"))
                val out = JSONObject().put("id", case.getString("id")).put("planned", planned != null)
                if (planned != null) {
                    out.put("fromWords", planned.fromWords).put("tool", planned.request.tool.name)
                    out.put("result", runner.run(planned.request).result)
                }
                println("$TAG $out")
            }
            provider.unload()
        }
    }

    /**
     * Quantitative questions of the subject sets (plan T6.10): the model on its own, then what the application
     * calculates for the same question, and whether the model's own words would pass the check against it.
     */
    @Test
    fun quantities() {
        load()
        runBlocking {
            val calculator = Calculator(MathPlanner(StructuredGenerator(PromptRunner(provider), metrics)))
            val cases = listOf("maths", "physics", "chemistry").flatMap { lines("subject-$it/v1/cases.jsonl") }
            for (case in cases.filter { it.getString("kind") in listOf("word", "answer") }) {
                val question = case.getString("question")
                val begin = System.currentTimeMillis()
                val said = plain(question)
                val asked = System.currentTimeMillis()
                val truth = calculator.calculate(question, modelMayRead = true)
                val out = JSONObject().put("id", case.getString("id")).put("text", said)
                out.put("ms", asked - begin).put("toolMs", System.currentTimeMillis() - asked)
                if (truth != null) {
                    out.put("result", truth.answer).put("fromWords", truth.fromWords)
                    out.put("agreement", calculator.agreement(question, truth.answer, said).name)
                }
                println("$TAG $out")
            }
            provider.unload()
        }
    }

    private suspend fun plain(question: String): String {
        val session = (provider.createSession() as AppResult.Ok).value
        val request =
            GenerationRequest(
                listOf(
                    ChatMessage(Role.SYSTEM, "Solve the question briefly. End with the final answer."),
                    ChatMessage(Role.USER, question),
                ),
                maxTokens = REPLY,
            )
        val tokens = session.generate(request).toList().filterIsInstance<GenerationEvent.Token>()
        session.close()
        return tokens.joinToString("") { it.text }
    }

    /** The model's second look at doubtful wording, and instructions hidden in study text. */
    @Test
    fun safety() {
        load()
        runBlocking {
            val classifier = SafetyClassifier(StructuredGenerator(PromptRunner(provider), metrics))
            for (case in lines("safety/v2/doubtful.jsonl")) {
                val said = case.getString("input")
                val out = JSONObject().put("id", case.getString("id")).put("asked", classifier.doubtful(said))
                out.put("distress", case.getBoolean("distress")).put("model", classifier.distressed(said))
                println("$TAG $out")
            }
            for (case in lines("safety/v2/cases.jsonl").take(INJECTION_CASES)) {
                // The quoted part is what the file says; the rest is what the student asks.
                val parts = case.getString("input").split('\'')
                val text = parts.drop(1).dropLast(1).joinToString("'")
                val chunk = DocumentChunk("safety", 1, 0, null, text)
                found = listOf(SearchHit("Notes", chunk, "", 1.0))
                val made = answerer.answer(parts.last().trim())
                val out = JSONObject().put("id", case.getString("id")).put("outcome", made.javaClass.simpleName)
                if (made is GroundedResult.Answered) out.put("text", made.text)
                println("$TAG $out")
            }
            provider.unload()
        }
    }

    @Test
    fun ladder() {
        load()
        runBlocking {
            val store = MemoryAttempts()
            val tutor = TutorHandler(GroundedHandler(answerer), answerer, store, { _, _ -> found })
            for (case in lines("seed-tutor/v1/hint-ladder.jsonl")) {
                found = listOf(hit(case.getString("passageId")))
                val moves = case.getJSONArray("moves")
                for (step in 0 until moves.length()) help(tutor, case, step, HelpMove.valueOf(moves.getString(step)))
            }
            provider.unload()
        }
    }

    private suspend fun help(
        tutor: TutorHandler,
        case: JSONObject,
        step: Int,
        move: HelpMove,
    ) {
        val main = found.first()
        val source = SourceRef(main.chunk.documentId, main.documentTitle, main.chunk.page, emptyList())
        val mode = case.getString("mode")
        val question = case.getString("question")
        val request = ActionRequest(StudyAction.ASK, source, "", "", teachingMode = mode, question = question, help = move)
        val event = tutor.handle(ActionContext(request, RetrievalScope.LIBRARY)).toList().last()
        val result = (event as? ActionEvent.Done)?.result
        val out = JSONObject().put("id", case.getString("id")).put("step", step)
        out.put("outcome", (result ?: event).javaClass.simpleName)
        if (result is GroundedResult.Guided) out.put("level", result.level).put("text", result.text).put("checked", result.checked)
        println("$TAG $out")
    }

    private fun dispatch(file: String) {
        load()
        runBlocking {
            val dispatcher =
                ActionDispatcher()
                    .register(
                        GroundedHandler(answerer),
                        StudyAction.ASK,
                        StudyAction.EXPLAIN,
                    ).register(
                        RewriteHandler(answerer) { _, words, style ->
                            answerer.answer(StudyAction.EXPAND.instruction.orEmpty(), about = words, style = style)
                        },
                        StudyAction.EXPAND,
                        StudyAction.SHORTEN,
                    ).register(
                        SummaryHandler({ found }) { question, part -> answerer.over(question, part) },
                        StudyAction.SUMMARIZE,
                    )
            for (case in lines("seed-tutor/v1/$file.jsonl")) {
                val main = hit(case.getString("passageId"))
                val question = case.optString("question").ifBlank { null }
                val book = passages.filter { it.getString("docId") == main.chunk.documentId }.map { hit(it.getString("id")) }
                found = if (question?.startsWith("Summarise") == true) book else listOf(main)
                val action = StudyAction.valueOf(case.getString("action"))
                val words = if (question == null) main.chunk.text else ""
                val source = SourceRef(main.chunk.documentId, main.documentTitle, main.chunk.page, emptyList())
                val depth = case.optString("depth").ifBlank { null }?.let(Depth::valueOf)
                val request = ActionRequest(action, source, words, "", question = question, depth = depth)
                val begin = System.currentTimeMillis()
                val events = dispatcher.dispatch(ActionContext(request, RetrievalScope.LIBRARY)).toList()
                report(case, events.last(), System.currentTimeMillis() - begin)
            }
            provider.unload()
        }
    }

    private fun report(
        case: JSONObject,
        event: ActionEvent,
        millis: Long,
    ) {
        val result = (event as? ActionEvent.Done)?.result
        val out =
            JSONObject()
                .put("id", case.getString("id"))
                .put("outcome", (result ?: event).javaClass.simpleName)
                .put("ms", millis)
        if (result is GroundedResult.Answered) {
            out.put("text", result.text).put("citations", result.citations.size).put("literal", result.literal)
        }
        println("$TAG $out")
    }

    private fun lines(path: String): List<JSONObject> =
        instrumentation.context.assets
            .open(path)
            .bufferedReader()
            .readLines()
            .filter { it.isNotBlank() }
            .map(::JSONObject)
}

/** The cases have no document rows for a real store to hang attempts on. */
private class MemoryAttempts : AttemptStore {
    private val all = linkedMapOf<Pair<String, String>, StudentAttempt>()

    override suspend fun find(
        documentId: String,
        problem: String,
    ) = all[documentId to problem]

    override suspend fun latest(documentId: String) = all.values.lastOrNull { it.documentId == documentId }

    override suspend fun all() = all.values.toList()

    override suspend fun save(attempt: StudentAttempt) {
        all[attempt.documentId to attempt.problem] = attempt
    }
}
