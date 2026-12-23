package com.gru.app.benchmark

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.ai.litert.LiteRtLanguageModelProvider
import com.gru.app.core.aiapi.ModelSession
import com.gru.app.core.common.AndroidDispatchers
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.Accelerator
import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelAsset
import com.gru.app.core.model.Role
import com.gru.app.core.model.SamplingParams
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.time.Instant

/**
 * Plan Part 2.10: load time, first token, speed, memory, battery, heat and answers on the task set, through the
 * app's own provider. Needs a model at `/data/local/tmp/gru-model.litertlm`; skipped without one. Arguments:
 * `backend` (cpu or gpu), `context` (tokens), `soakMinutes` (20 for a real device run). Answers are only recorded
 * here; `tools/bench_report.py` scores them on the PC.
 */
class ModelBenchmarkTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val arguments = InstrumentationRegistry.getArguments()
    private val model = File("/data/local/tmp/gru-model.litertlm")

    private class Task(
        val id: String,
        val kind: String,
        val prompt: String,
        val expected: String,
        val schema: String? = null,
    )

    @Test
    fun runModelBenchmark() =
        runBlocking {
            assumeTrue("no model pushed", model.canRead())
            val accelerator = Accelerator.valueOf((arguments.getString("backend") ?: "cpu").uppercase())
            val length = (arguments.getString("context") ?: "2048").toInt()
            val soakMinutes = (arguments.getString("soakMinutes") ?: "0").toInt()
            val provider = LiteRtLanguageModelProvider(context.cacheDir, AndroidDispatchers())
            val result =
                JSONObject()
                    .put("resultSchema", 2)
                    .put("timestamp", Instant.now().toString())
                    .put("label", if (isEmulator()) "EMULATOR-ONLY" else "REAL-DEVICE")
                    .put("device", "${Build.MANUFACTURER} ${Build.MODEL}, API ${Build.VERSION.SDK_INT}")
                    .put("modelBytes", model.length())
                    .put("accelerator", accelerator.name)
                    .put("contextLength", length)
                    .put("conditions", conditions())
            val output = outputFile(accelerator, length)
            val asset =
                ModelAsset("bench", "1", "", "", model.length(), "", length, setOf("en"), "", 0, setOf("litert"), setOf())

            val loadStart = System.nanoTime()
            val loaded = provider.load(asset, model, LoadConfig(contextLength = length, accelerator = accelerator))
            result.put("loadMs", millisSince(loadStart)).put("loaded", loaded is AppResult.Ok)
            output.writeText(result.toString(2))
            check(loaded is AppResult.Ok) { "load failed: $loaded" }

            val session = (provider.createSession() as AppResult.Ok).value
            val answers = JSONArray()
            result.put("tasks", answers)
            val constrained = provider.capabilities()?.supportsConstrainedDecoding == true
            for (task in tasks()) {
                answers.put(session.answer(task, constrained))
                result.put("peakResidentKb", peakKb())
                output.writeText(result.toString(2))
            }
            if (soakMinutes > 0) soak(session, soakMinutes, result, output)
            result.put("peakResidentKb", peakKb()).put("conditionsAfter", conditions()).put("finished", true)
            output.writeText(result.toString(2))
            provider.unload()
        }

    /** Asks as the app does: a schema constrains the reply only where the provider says so, else it is put in words. */
    private suspend fun ModelSession.answer(
        task: Task,
        constrained: Boolean = false,
    ): JSONObject {
        val inWords = task.schema?.takeUnless { constrained }?.let { "\nReply with only JSON matching this schema: $it" }
        val request =
            GenerationRequest(
                messages = listOf(ChatMessage(Role.USER, task.prompt + inWords.orEmpty())),
                maxTokens = MAX_TOKENS,
                sampling = SamplingParams(temperature = 0.0),
                outputSchema = task.schema?.takeIf { constrained },
            )
        val events = generate(request).toList()
        val metrics = events.filterIsInstance<GenerationEvent.Metrics>().singleOrNull()
        return JSONObject()
            .put("id", task.id)
            .put("kind", task.kind)
            .put("expected", task.expected)
            .put("schema", task.schema ?: JSONObject.NULL)
            .put("answer", events.filterIsInstance<GenerationEvent.Token>().joinToString("") { it.text })
            .put("end", events.last().toString())
            .put("firstTokenMs", metrics?.firstTokenMs ?: JSONObject.NULL)
            .put("totalMs", metrics?.totalMs ?: JSONObject.NULL)
            .put("promptTokens", metrics?.promptTokens ?: JSONObject.NULL)
            .put("outputTokens", metrics?.outputTokens ?: JSONObject.NULL)
    }

    /** Generates without pause and notes speed, heat and battery once a round, to show slowing over time. */
    private suspend fun soak(
        session: ModelSession,
        minutes: Int,
        result: JSONObject,
        output: File,
    ) {
        val rounds = JSONArray()
        result.put("soakMinutes", minutes).put("soak", rounds)
        val start = System.nanoTime()
        val task = Task("soak", "soak", "Explain Newton's three laws of motion to a student.", "")
        while (millisSince(start) < minutes * MILLIS_PER_MINUTE) {
            val reply = session.answer(task)
            rounds.put(
                JSONObject()
                    .put("atMs", millisSince(start))
                    .put("firstTokenMs", reply.get("firstTokenMs"))
                    .put("totalMs", reply.get("totalMs"))
                    .put("outputTokens", reply.get("outputTokens"))
                    .put("conditions", conditions()),
            )
            output.writeText(result.toString(2))
        }
    }

    private fun tasks(): List<Task> {
        val passages = lines("seed-docs/v1/passages.jsonl").associate { it.getString("id") to it.getString("text") }
        val questions = lines("seed-retrieval/v1/questions.jsonl")
        val grounded =
            questions.filter { !it.getBoolean("mustAbstain") }.everyNth(GROUNDED).map {
                val passage = passages.getValue(it.getJSONArray("expectedPassageIds").getString(0))
                Task(it.getString("id"), "grounded", groundedPrompt(passage, it), it.getString("expectedAnswer"))
            }
        // An unanswerable question is paired with a passage from elsewhere, so the right reply is to say so.
        val abstain =
            questions.filter { it.getBoolean("mustAbstain") }.everyNth(ABSTAIN).mapIndexed { index, it ->
                Task(it.getString("id"), "abstain", groundedPrompt(passages.values.elementAt(index), it), "")
            }
        val structured =
            lines("structured-output/v1/prompts.jsonl").everyNth(STRUCTURED).map {
                val schema = it.getJSONObject("schema").toString()
                Task(it.getString("id"), "structured", it.getString("prompt"), "", schema)
            }
        val maths =
            lines("verified-math/v1/problems.jsonl").everyNth(MATHS).map {
                val prompt = it.getString("problem") + " End with the final result on its own line."
                Task(it.getString("id"), "maths", prompt, it.getString("expectedResult"))
            }
        return grounded + abstain + structured + maths
    }

    private fun groundedPrompt(
        passage: String,
        question: JSONObject,
    ) = "Answer using only this passage. If the passage does not contain the answer, say you do not know.\n\n" +
        "Passage: $passage\n\nQuestion: ${question.getString("question")}"

    /** [count] items spread evenly over the list, the same ones every run. */
    private fun <T> List<T>.everyNth(count: Int): List<T> = (0 until minOf(count, size)).map { this[it * size / count] }

    private fun lines(path: String): List<JSONObject> =
        instrumentation.context.assets
            .open(path)
            .bufferedReader()
            .readLines()
            .filter { it.isNotBlank() }
            .map { JSONObject(it) }

    private fun conditions(): JSONObject {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return JSONObject()
            .put("batteryPercent", battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1)
            .put("plugged", (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0)
            .put("batteryTenthsC", battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1)
            .put("thermalStatus", if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) power.currentThermalStatus else -1)
    }

    private fun peakKb(): Long =
        File("/proc/self/status")
            .readLines()
            .firstOrNull { it.startsWith("VmHWM") }
            ?.filter { it.isDigit() }
            ?.toLongOrNull() ?: -1

    private fun outputFile(
        accelerator: Accelerator,
        length: Int,
    ): File {
        val stamp = Instant.now().epochSecond
        val name = "model-$stamp-${Build.MODEL}-${accelerator.name}-$length.json".replace(' ', '_')
        return File(File(context.filesDir, "benchmarks").apply { mkdirs() }, name)
    }

    private fun isEmulator(): Boolean = Build.HARDWARE.contains("ranchu") || Build.HARDWARE.contains("goldfish")

    private fun millisSince(startNanos: Long): Long = (System.nanoTime() - startNanos) / NANOS_PER_MILLI

    private companion object {
        const val MAX_TOKENS = 200
        const val GROUNDED = 20
        const val ABSTAIN = 8
        const val STRUCTURED = 20
        const val MATHS = 12
        const val NANOS_PER_MILLI = 1_000_000L
        const val MILLIS_PER_MINUTE = 60_000L
    }
}
