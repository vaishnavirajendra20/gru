package com.gru.app.ai.litert

import android.content.Context
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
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

/**
 * Measures one accelerator (Part 2.8), named by the `accelerator` instrumentation argument, and logs one JSON line.
 * One per process, because a failing accelerator can take the process down. Run it with
 * `tools/probe_acceleration.ps1`, which also collects the runtime's own log as evidence of what was used.
 */
class AccelerationProbeTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val model = File("/data/local/tmp/gru-model.litertlm")

    @Test
    fun measure() =
        runBlocking {
            val name = InstrumentationRegistry.getArguments().getString("accelerator")
            assumeTrue("no accelerator argument", name != null && model.canRead())
            val accelerator = Accelerator.valueOf(requireNotNull(name))
            val provider = LiteRtLanguageModelProvider(context.cacheDir, AndroidDispatchers())
            val asset =
                ModelAsset("probe", "1", "qwen3", "int8", 0, "", CONTEXT, setOf("en"), "apache-2.0", 0, setOf("litert"), setOf())
            val result = JSONObject().put("accelerator", accelerator.name).put("sdk", Build.VERSION.SDK_INT)
            result.put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
            val started = SystemClock.elapsedRealtime()
            val loaded = provider.load(asset, model, LoadConfig(accelerator, CONTEXT))
            result.put("loadMs", SystemClock.elapsedRealtime() - started)
            if (loaded is AppResult.Err) {
                result.put("error", loaded.error.name)
            } else {
                result.put("replies", replies(provider))
                result.put("pssMb", Debug.getPss() / KB_PER_MB)
                result.put("thermalStatus", thermal())
                result.put("batteryMicroAmps", current())
                provider.unload()
            }
            Log.i("gru-probe", result.toString())
            Unit
        }

    /** Fixed questions, greedy, so answers can be compared between accelerators for quality parity. */
    private suspend fun replies(provider: LiteRtLanguageModelProvider): JSONArray {
        val all = JSONArray()
        val session = (provider.createSession() as AppResult.Ok).value
        QUESTIONS.forEach { question ->
            val request =
                GenerationRequest(
                    listOf(ChatMessage(Role.USER, question)),
                    maxTokens = TOKENS,
                    sampling = SamplingParams(temperature = 0.0),
                )
            val events = session.generate(request).toList()
            val metrics = events.filterIsInstance<GenerationEvent.Metrics>().lastOrNull()
            all.put(
                JSONObject()
                    .put("text", events.filterIsInstance<GenerationEvent.Token>().joinToString("") { it.text })
                    .put("end", events.lastOrNull().toString())
                    .put("ttftMs", metrics?.firstTokenMs ?: -1)
                    .put("totalMs", metrics?.totalMs ?: -1)
                    .put("outputTokens", metrics?.outputTokens ?: -1),
            )
        }
        return all
    }

    private fun thermal(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            (context.getSystemService(Context.POWER_SERVICE) as PowerManager).currentThermalStatus
        } else {
            -1
        }

    private fun current(): Int =
        (context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)

    private companion object {
        const val CONTEXT = 1024
        const val TOKENS = 64
        const val KB_PER_MB = 1024
        val QUESTIONS =
            listOf(
                "What is 2 plus 3? Reply with the number.",
                "Name the three states of matter.",
                "In one sentence, what is photosynthesis?",
            )
    }
}
