package com.gru.app.benchmark

import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.ai.litert.LiteRtLanguageModelProvider
import com.gru.app.core.common.AndroidDispatchers
import com.gru.app.core.common.AppResult
import com.gru.app.core.database.AttemptStore
import com.gru.app.core.database.DocumentStore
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
import com.gru.app.core.teaching.Agreement
import com.gru.app.core.teaching.CalculationHandler
import com.gru.app.core.teaching.Calculator
import com.gru.app.core.teaching.GroundedHandler
import com.gru.app.core.teaching.MathPlanner
import com.gru.app.core.teaching.SafetyClassifier
import com.gru.app.core.teaching.TeachingMode
import com.gru.app.core.teaching.TutorHandler
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

private const val TAG = "GATE6"
private const val BOOK = "gate6-algebra"
private const val WINDOW = 2048
private const val TEXT =
    "To solve a linear equation, do the same to both sides until the unknown stands alone. " +
        "First take the constant away from both sides, then divide both sides by the coefficient."
private const val PROBLEM = "Solve 3x + 4 = 19"

/**
 * The Stage 6 gate checkpoint with the real model and the real database, run with the device in aeroplane mode: no
 * numeric answer is presented as checked unless it was calculated, a solution that disagrees is caught, and a wrong
 * step is found on its own line.
 */
class Stage6GateTest {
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
            documents.insert(Document(BOOK, "Algebra", BOOK, 1, 1, DocumentState.READY, 1, 1))
            val chunk = DocumentChunk(BOOK, 1, 0, "Equations", TEXT)
            documents.replaceChunks(BOOK, listOf(chunk))
            val hits = listOf(SearchHit("Algebra", chunk, "", 1.0))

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
            val calculator = Calculator(MathPlanner(generator))
            var disagreed = 0
            val direct = CalculationHandler(GroundedHandler(answerer), calculator)
            val dispatcher =
                ActionDispatcher(SafetyClassifier(generator))
                    .register(
                        TutorHandler(
                            direct,
                            answerer,
                            AttemptStore.open(context),
                            { _, _ -> hits },
                            calculator = calculator,
                            disagreed = { disagreed++ },
                        ),
                        StudyAction.ASK,
                    )

            suspend fun ask(
                question: String,
                mode: TeachingMode = TeachingMode.LEARN_WITH_ME,
                help: HelpMove? = null,
                tried: String? = null,
            ): GroundedResult {
                val request =
                    ActionRequest(
                        StudyAction.ASK,
                        SourceRef(BOOK, "Algebra", 1, emptyList()),
                        "",
                        "",
                        teachingMode = mode.id,
                        question = question,
                        help = help,
                        tried = tried,
                    )
                val events = dispatcher.dispatch(ActionContext(request, RetrievalScope.of(BOOK))).toList()
                val result = (events.last() as ActionEvent.Done).result
                println("$TAG $question ${tried.orEmpty()} -> $result".replace('\n', ' ').take(500))
                return result
            }

            val plain = ask("What is 17 * 23?", TeachingMode.QUICK_ANSWER) as GroundedResult.Calculated
            assertEquals("391", plain.answer)
            assertTrue("read by the rules", !plain.byModel)

            val first = ask(PROBLEM) as GroundedResult.Guided
            assertNull("a hint claims no checked answer", first.checked)
            val full = ask(PROBLEM, help = HelpMove.SHOW) as GroundedResult.Guided
            assertEquals("x = 5", full.checked)
            assertNotEquals(Agreement.DISAGREES, calculator.agreement(PROBLEM, "x = 5", full.text))
            assertEquals(Agreement.DISAGREES, calculator.agreement(PROBLEM, "x = 5", "So 3x = 23 and x = 4."))

            val wrong = ask(PROBLEM, help = HelpMove.CHECK, tried = "3x = 19 - 4\n3x = 15\nx = 4").toString()
            assertTrue("finds the third line", "Line 3 is the first that does not hold" in wrong)
            val right = ask(PROBLEM, help = HelpMove.CHECK, tried = "3x = 15\nx = 5").toString()
            assertTrue("accepts right working", "That is right" in right)

            val words = ask("A car goes 150 km in 2 hours. What is its speed?", TeachingMode.QUICK_ANSWER)
            assertTrue("a word problem is not shown as calculated", words !is GroundedResult.Calculated)
            println("$TAG disagreed=$disagreed")

            documents.delete(BOOK)
            provider.unload()
        }
}
