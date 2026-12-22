package spikellama

import androidx.test.platform.app.InstrumentationRegistry
import com.arm.aichat.AiChat
import com.arm.aichat.InferenceEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import java.io.File
import java.time.Instant

/**
 * T1.5.2: runs the same 10-prompt set as SPIKE-A through the llama.cpp Android binding, counting real tokens
 * (one Flow emission is one token piece), then a cancellation check. Writes files/spike-llama.json.
 * Arguments: -e runs N, -e model <file name in files/>.
 */
class LlamaSpikeTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val context = instr.targetContext
    private val args = InstrumentationRegistry.getArguments()
    private val assets = instr.context.assets

    private fun lines(path: String) = assets.open(path).bufferedReader().readLines().filter { it.isNotBlank() }.map { JSONObject(it) }

    private fun prompts(): List<Pair<String, String>> {
        val passages = lines("seed-docs/v1/passages.jsonl").associate { it.getString("id") to it.getString("text") }
        val questions = lines("seed-retrieval/v1/questions.jsonl").associateBy { it.getString("id") }
        val structured = lines("structured-output/v1/prompts.jsonl").associateBy { it.getString("id") }
        val out = ArrayList<Pair<String, String>>()
        listOf("rq-algebra-basics-p02-2", "rq-mechanics-p05-2", "rq-atoms-bonding-p06-1", "rq-reactions-moles-p05-2", "rq-energy-electricity-p08-2")
            .forEach { id ->
                val q = questions.getValue(id)
                val passage = passages.getValue(q.getJSONArray("expectedPassageIds").getString(0))
                out += "grounded:$id" to "Answer using only this passage. If the passage does not contain the answer, say so.\n\nPassage: $passage\n\nQuestion: ${q.getString("question")}"
            }
        out += "explain:quadratic-formula" to "Explain the quadratic formula to a student in a short paragraph."
        out += "explain:newton-second-law" to "Explain Newton's second law to a student in a short paragraph."
        out += "explain:covalent-bond" to "Explain what a covalent bond is to a student in a short paragraph."
        listOf("so-001", "so-021").forEach { id ->
            val p = structured.getValue(id)
            out += "structured:$id" to p.getString("prompt") + "\nReturn only JSON matching this schema: " + p.getJSONObject("schema")
        }
        return out
    }

    // Protocol value is 256; emulator runs pass -e maxNew to keep them finishable.
    private val maxNew = args.getString("maxNew", "256").toInt()

    private fun peakKb(): Long =
        File("/proc/self/status").readLines().firstOrNull { it.startsWith("VmHWM") }?.filter { it.isDigit() }?.toLongOrNull() ?: -1

    @Test
    fun runPromptSet() {
        val runs = args.getString("runs", "3").toInt()
        val model = File(context.filesDir, args.getString("model", "model.gguf"))
        check(model.isFile) { "model missing: ${model.path}" }
        val result = JSONObject().apply {
            put("startedAt", Instant.now().toString())
            put("model", model.name)
            put("modelBytes", model.length())
            put("maxNewTokens", maxNew)
            put("runs", JSONArray())
        }
        val out = File(context.filesDir, "spike-llama.json")
        val all = prompts()
        val engine = AiChat.getInferenceEngine(context)
        repeat(runs) { runIndex ->
            val run = JSONObject()
            result.getJSONArray("runs").put(run)
            val loadStart = System.nanoTime()
            runBlocking { engine.loadModel(model.path) }
            run.put("loadMs", (System.nanoTime() - loadStart) / 1e6)
            val perPrompt = JSONArray()
            run.put("prompts", perPrompt)
            all.forEachIndexed { i, (id, text) ->
                // The binding keeps chat history and has no reset call, so reload to give each prompt a fresh context.
                if (i > 0) reload(engine, model)
                // "/no_think" is Qwen3's switch, matching enable_thinking=false in the LiteRT-LM run.
                perPrompt.put(timePrompt(engine, id, "$text /no_think"))
                out.writeText(result.toString(2))
            }
            if (runIndex == 0) {
                reload(engine, model)
                run.put("cancellation", cancellationCheck(engine))
            }
            run.put("peakResidentKbAfterRun", peakKb())
            engine.cleanUp()
            run.put("runIndex", runIndex + 1)
            out.writeText(result.toString(2))
        }
        engine.destroy()
        result.put("finishedAt", Instant.now().toString())
        out.writeText(result.toString(2))
    }

    private fun reload(engine: InferenceEngine, model: File) {
        engine.cleanUp()
        runBlocking { engine.loadModel(model.path) }
    }

    private fun timePrompt(engine: InferenceEngine, id: String, text: String): JSONObject {
        val sb = StringBuilder()
        var tokens = 0
        var firstMs = -1.0
        var lastMs = 0.0
        val start = System.nanoTime()
        runBlocking {
            engine.sendUserPrompt(text, maxNew).collect { piece ->
                val now = (System.nanoTime() - start) / 1e6
                if (firstMs < 0) firstMs = now
                lastMs = now
                tokens++
                sb.append(piece)
            }
        }
        val decodeSec = (lastMs - firstMs) / 1000.0
        return JSONObject().apply {
            put("id", id)
            put("ttftMs", firstMs)
            put("tokens", tokens)
            put("tokensPerSecDecode", if (tokens > 1 && decodeSec > 0) (tokens - 1) / decodeSec else JSONObject.NULL)
            put("totalMs", lastMs)
            put("textHead", sb.toString().take(400))
        }
    }

    /** Cancel after 20 tokens by taking only 20 from the flow, then run a second prompt and check it completes. */
    private fun cancellationCheck(engine: InferenceEngine): JSONObject {
        val r = JSONObject()
        try {
            var cancelAt = 0L
            val got = ArrayList<String>()
            runBlocking { engine.sendUserPrompt("Count from 1 to 200 in words.", maxNew).take(20).collect {
                got += it
                if (got.size == 20) cancelAt = System.nanoTime()
            } }
            r.put("tokensBeforeCancel", got.size)
            r.put("cancelLatencyMs", (System.nanoTime() - cancelAt) / 1e6)
            val again = runBlocking { engine.sendUserPrompt("Say hello.", 16).first() }
            r.put("nextPromptWorksAfterCancel", again.isNotEmpty())
        } catch (t: Throwable) {
            r.put("error", t.toString())
        }
        return r
    }
}
