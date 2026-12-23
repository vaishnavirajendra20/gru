package com.gru.app.ai.litert

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.aiapi.ModelSession
import com.gru.app.core.aiapi.languageModelContract
import com.gru.app.core.common.AndroidDispatchers
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.Accelerator
import com.gru.app.core.model.AppError
import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.CompletionReason
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelAsset
import com.gru.app.core.model.Role
import com.gru.app.core.model.SamplingParams
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Runs a real model through the interface only. Push the model to `/data/local/tmp/gru-model.litertlm` first; without
 * it the model tests are skipped.
 */
class LiteRtProviderTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val model = File("/data/local/tmp/gru-model.litertlm")
    private val provider = LiteRtLanguageModelProvider(context.cacheDir, AndroidDispatchers())
    private val asset =
        ModelAsset("test", "1", "qwen3", "int8", 0, "", CONTEXT, setOf("en"), "apache-2.0", 0, setOf("litert"), setOf())

    private fun request(
        text: String,
        maxTokens: Int,
        schema: String? = null,
        stops: List<String> = emptyList(),
    ) = GenerationRequest(
        messages = listOf(ChatMessage(Role.USER, text)),
        maxTokens = maxTokens,
        sampling = SamplingParams(temperature = 0.0),
        stopSequences = stops,
        outputSchema = schema,
    )

    private suspend fun ModelSession.ask(request: GenerationRequest): Pair<String, GenerationEvent> {
        val events = generate(request).toList()
        val text = events.filterIsInstance<GenerationEvent.Token>().joinToString("") { it.text }
        Log.i(TAG, "reply=$text end=${events.last()}")
        return text to events.last()
    }

    @Test
    fun missingAndCorruptFilesAreTypedErrors() =
        runBlocking {
            val config = LoadConfig(Accelerator.CPU, CONTEXT)
            val missing = provider.load(asset, File(context.cacheDir, "none"), config)
            assertEquals(AppResult.Err(AppError.ModelMissing), missing)
            val bad = File(context.cacheDir, "bad.litertlm").apply { writeText("not a model") }
            assertEquals(AppResult.Err(AppError.ModelCorrupt), provider.load(asset, bad, config))
        }

    @Test
    fun realModelKeepsTheProviderContract() =
        runBlocking {
            assumeTrue("no model pushed", model.canRead())
            val broken = languageModelContract(provider, asset, model, LoadConfig(Accelerator.CPU, CONTEXT))
            assertEquals(emptyList<String>(), broken)
        }

    @Test
    fun realModelAnswersStopsCancelsAndFollowsASchema() =
        runBlocking {
            assumeTrue("no model pushed", model.canRead())
            assertEquals(AppResult.Ok(Unit), provider.load(asset, model, LoadConfig(Accelerator.CPU, CONTEXT)))
            // Features must not constrain this model: its constrained fields come out as punctuation (D-032).
            assertEquals(false, provider.capabilities()?.supportsConstrainedDecoding)
            val session = (provider.createSession() as AppResult.Ok).value

            val (answer, end) = session.ask(request("What is 2 plus 3? Reply with the number.", SHORT))
            assertTrue(answer, "5" in answer)
            assertTrue(end is GenerationEvent.Completed)

            val (cut, cutEnd) = session.ask(request("Count: 1, 2, 3, 4, 5, 6", SHORT, stops = listOf(",")))
            assertTrue(cut, "," !in cut)
            assertEquals(GenerationEvent.Completed(CompletionReason.STOP_SEQUENCE), cutEnd)

            val limited = session.generate(request("Count from 1 to 200 in words.", FEW)).toList()
            val metrics = limited.filterIsInstance<GenerationEvent.Metrics>().single()
            Log.i(TAG, "metrics=$metrics")
            assertEquals(GenerationEvent.Completed(CompletionReason.MAX_TOKENS), limited.last())

            val history =
                listOf(
                    ChatMessage(Role.SYSTEM, "Answer in one short sentence."),
                    ChatMessage(Role.USER, "My favourite colour is teal. Remember it."),
                    ChatMessage(Role.ASSISTANT, "I will remember teal."),
                    ChatMessage(Role.USER, "What is my favourite colour?"),
                )
            val (recalled, _) = session.ask(request("", SHORT).copy(messages = history))
            assertTrue(recalled, "teal" in recalled.lowercase())

            // Leaving the stream early must not break the next request.
            session.generate(request("Count from 1 to 200 in words.", LONG)).first { it is GenerationEvent.Token }

            val schema =
                """{"type":"object","properties":{"answer":{"type":"integer"}},""" +
                    """"required":["answer"],"additionalProperties":false}"""
            val (json, _) = session.ask(request("What is 2 plus 3? Answer in JSON.", SHORT, schema = schema))
            assertTrue(json, JSONObject(json.trim()).has("answer"))

            // The keywords the conversation summary relies on must be accepted by the runtime.
            val bounded =
                """{"type":"object","properties":{"summary":{"type":"string","maxLength":900}},""" +
                    """"required":["summary"],"additionalProperties":false}"""
            val (summary, _) = session.ask(request("Summarise in JSON: we talked about cells.", LONG, schema = bounded))
            assertTrue(summary, JSONObject(summary.trim()).has("summary"))

            provider.unload()
            assertEquals(AppResult.Err(AppError.ModelMissing), provider.createSession())
        }

    private companion object {
        const val TAG = "gru-litert-test"
        const val CONTEXT = 1024
        const val SHORT = 40
        const val FEW = 8
        const val LONG = 400
    }
}
