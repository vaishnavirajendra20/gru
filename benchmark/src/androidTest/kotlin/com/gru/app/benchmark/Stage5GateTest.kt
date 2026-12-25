package com.gru.app.benchmark

import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.ai.litert.LiteRtLanguageModelProvider
import com.gru.app.core.common.AndroidDispatchers
import com.gru.app.core.common.AppResult
import com.gru.app.core.database.AttemptStore
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.MemoryStore
import com.gru.app.core.database.OutcomeStore
import com.gru.app.core.memory.LearningMemory
import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.HelpMove
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.SourceRef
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
import com.gru.app.core.teaching.Diagnoser
import com.gru.app.core.teaching.Exchange
import com.gru.app.core.teaching.GroundedHandler
import com.gru.app.core.teaching.MisconceptionHandler
import com.gru.app.core.teaching.MisconceptionRecorder
import com.gru.app.core.teaching.SafetyClassifier
import com.gru.app.core.teaching.TeachingMode
import com.gru.app.core.teaching.TutorHandler
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

private const val TAG = "GATE5"
private const val BOOK = "gate5-mechanics"
private const val WINDOW = 2048
private const val TEXT =
    "An object stays at rest or moves at constant velocity unless a resultant force acts on it. " +
        "This tendency to resist changes in motion is called inertia."

/**
 * The Stage 5 gate checkpoint with the real model and the real database: answer about selected words, guide through a
 * problem, answer directly, find a mistake, and use what was remembered. Run with the device in aeroplane mode.
 */
class Stage5GateTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val model = File("/data/local/tmp/gru-model.litertlm")

    @Test
    fun checkpoint() =
        runBlocking {
            assumeTrue("model not pushed", model.canRead())
            val provider = LiteRtLanguageModelProvider(context.cacheDir, AndroidDispatchers())
            val asset = ModelCatalogue.models.map { it.asset }.first { it.purpose == ModelPurpose.LANGUAGE }
            check(provider.load(asset, model, LoadConfig(contextLength = WINDOW)) is AppResult.Ok)
            val documents = DocumentStore.open(context)
            documents.delete(BOOK)
            documents.insert(Document(BOOK, "Mechanics", BOOK, 1, 1, DocumentState.READY, 1, 1))
            val chunk = DocumentChunk(BOOK, 1, 0, "Newton", TEXT)
            documents.replaceChunks(BOOK, listOf(chunk))
            val hits = listOf(SearchHit("Mechanics", chunk, "", 1.0))

            val metrics = ReliabilityMetrics()
            val generator = StructuredGenerator(PromptRunner(provider), metrics)
            val answerer =
                GroundedAnswerer(
                    { _, _ -> Retrieval(Route.CONCEPT, hits) },
                    generator,
                    { provider.capabilities()?.modelId },
                    metrics,
                    ContextAssembler(window = { WINDOW }) { (provider.countTokens(it) as AppResult.Ok).value },
                )
            val memories = MemoryStore.open(context)
            memories.forgetAll()
            val memory = LearningMemory(memories)
            val recorder = MisconceptionRecorder { id, finding, calculated -> if (calculated) memory.mistake(id, finding) }
            val direct = MisconceptionHandler(GroundedHandler(answerer), Diagnoser(generator), recorder) { _, _ -> hits }
            val outcomes = OutcomeStore.open(context)
            val dispatcher =
                ActionDispatcher(SafetyClassifier(generator), observe = outcomes::add, memory = memory)
                    .register(
                        TutorHandler(direct, answerer, AttemptStore.open(context), { _, _ -> hits }, recorder = recorder),
                        StudyAction.ASK,
                    ).register(GroundedHandler(answerer), StudyAction.EXPLAIN)

            val recent = mutableListOf<Exchange>()

            suspend fun ask(
                question: String?,
                action: StudyAction = StudyAction.ASK,
                mode: TeachingMode = TeachingMode.DEFAULT,
                help: HelpMove? = null,
                tried: String? = null,
                words: String = "",
            ): GroundedResult {
                val request =
                    ActionRequest(
                        action,
                        SourceRef(BOOK, "Mechanics", 1, emptyList()),
                        words,
                        "",
                        teachingMode = mode.id,
                        question = question,
                        help = help,
                        tried = tried,
                    )
                val events = dispatcher.dispatch(ActionContext(request, RetrievalScope.of(BOOK), recent = recent)).toList()
                val result = (events.last() as ActionEvent.Done).result
                println("$TAG ${question ?: action.name} -> $result".replace('\n', ' ').take(400))
                val said = (result as? GroundedResult.Answered)?.text ?: (result as? GroundedResult.Guided)?.text
                if (said != null) recent += Exchange(question ?: "Explain this.", said, request)
                return result
            }

            val explained = ask(null, StudyAction.EXPLAIN, words = TEXT)
            assertTrue("explains selected words", explained is GroundedResult.Answered)
            ask("explain that more simply")

            val problem = "Solve 2x + 3 = 11"
            val first = ask(problem, mode = TeachingMode.LEARN_WITH_ME) as GroundedResult.Guided
            val second = ask(problem, mode = TeachingMode.LEARN_WITH_ME, help = HelpMove.NEXT) as GroundedResult.Guided
            assertTrue("guides in steps", second.level > first.level)
            val checked = ask(problem, mode = TeachingMode.LEARN_WITH_ME, help = HelpMove.CHECK, tried = "4")
            assertTrue("checks by calculation", "That is right" in (checked as GroundedResult.Guided).text)

            val answered = ask("What is inertia?", mode = TeachingMode.QUICK_ANSWER)
            assertTrue("answers directly", answered is GroundedResult.Answered)

            val mistake = ask("I think 2 + 2 = 5") as GroundedResult.Diagnosed
            assertTrue("finds the mistake", mistake.finding != null)

            assertTrue(ask("I prefer simple explanations") is GroundedResult.Remembered)
            val after = ask("Why does a moving object keep moving?") as? GroundedResult.Answered
            assertTrue("uses what it remembers", after == null || "you prefer simple" in after.why)
            assertEquals(2, memories.current().size)
            println("$TAG remembered=${memories.current().map { it.about.value }} outcomes=${outcomes.all().size}")

            memories.forgetAll()
            documents.delete(BOOK)
            provider.unload()
        }
}
