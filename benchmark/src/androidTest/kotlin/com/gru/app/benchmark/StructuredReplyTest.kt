package com.gru.app.benchmark

import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.ai.litert.LiteRtLanguageModelProvider
import com.gru.app.core.common.AndroidDispatchers
import com.gru.app.core.common.AppResult
import com.gru.app.core.database.ConversationStore
import com.gru.app.core.memory.ContextBuilder
import com.gru.app.core.memory.SessionManager
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.model.Role
import com.gru.app.core.reliability.PromptRunner
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.reliability.StructuredGenerator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.UUID

private const val TAG = "SUMMARY"
private const val WINDOW = 1024

/** A topic word the summary of the older turns should keep, then those turns as question and answer. */
private val CONVERSATIONS =
    listOf(
        "cell" to
            listOf(
                "What is a cell?" to "A cell is the smallest living unit. It has a membrane around it and cytoplasm inside.",
                "What does the nucleus do?" to "The nucleus holds the DNA and controls what the cell does.",
                "What do mitochondria do?" to "Mitochondria release energy from glucose by aerobic respiration.",
            ),
        "force" to
            listOf(
                "What is a force?" to "A force is a push or a pull. It is measured in newtons.",
                "What is Newton's second law?" to "Resultant force equals mass times acceleration, F = ma.",
                "A 2 kg mass feels 10 N. What next?" to "Hint: rearrange F = ma to find the acceleration.",
            ),
        "acid" to
            listOf(
                "What is an acid?" to "An acid releases hydrogen ions in water and has a pH below 7.",
                "What happens when an acid meets an alkali?" to "They neutralise each other, forming a salt and water.",
                "How do I name the salt?" to "Take the metal from the alkali, then chloride for hydrochloric acid.",
            ),
        "quadratic" to
            listOf(
                "How do I solve x^2 - 5x + 6 = 0?" to "Look for two numbers that multiply to 6 and add to -5.",
                "Is it -2 and -3?" to "Yes. So the equation factorises as (x - 2)(x - 3) = 0.",
                "What are the roots then?" to "Set each bracket to zero and solve. Try it yourself first.",
            ),
    )

/**
 * D-032: the conversation summary, written by the real model through the app's own code, must read as words. Needs the
 * language model at /data/local/tmp/gru-model.litertlm; skipped without it. Each summary is printed to be read.
 */
class StructuredReplyTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun olderTurnsAreSummarisedInWords() =
        runBlocking {
            val model = File("/data/local/tmp/gru-model.litertlm")
            assumeTrue("no model pushed", model.canRead())
            val provider = LiteRtLanguageModelProvider(context.cacheDir, AndroidDispatchers())
            val asset = ModelCatalogue.models.first { it.asset.purpose == ModelPurpose.LANGUAGE }.asset
            val loaded = provider.load(asset, model, LoadConfig(contextLength = WINDOW))
            check(loaded is AppResult.Ok) { "load failed: $loaded" }

            val store = ConversationStore.open(context)
            val newId = { UUID.randomUUID().toString() }
            val sessions = SessionManager(store, System::currentTimeMillis, newId)
            val builder =
                ContextBuilder(
                    store,
                    provider,
                    StructuredGenerator(PromptRunner(provider)),
                    System::currentTimeMillis,
                    newId,
                )
            val bad = mutableListOf<String>()
            for ((topic, turns) in CONVERSATIONS) {
                val id = sessions.start(turns.first().first).id
                turns.forEach { (question, answer) ->
                    sessions.add(id, Role.USER, question)
                    sessions.add(id, Role.ASSISTANT, answer)
                }
                sessions.add(id, Role.USER, "Can you explain that again?")
                // An answer this long leaves so little room that the older turns have to be summarised.
                val summary = builder.build(id, Prompts.TUTOR_BASIC, maxAnswerTokens = 600).earlier
                println("$TAG $topic byModel=${summary?.byModel} text=${summary?.text}")
                if (summary?.byModel != true || topic !in summary.text.lowercase()) bad += topic
                store.delete(id)
            }
            provider.unload()
            assertEquals(emptyList<String>(), bad)
        }
}
