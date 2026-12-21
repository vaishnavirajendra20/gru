package spikea

import androidx.test.platform.app.InstrumentationRegistry
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import java.io.File
import java.time.Instant

/**
 * SPIKE-A: runs the fixed prompt set `runs` times against one model file and writes files/spike-a-<backend>.json
 * after every run so partial results survive a crash. Arguments: -e backend cpu|gpu, -e runs N, -e model <file name>.
 */
class SpikeATest {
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

    private fun peakKb(): Long =
        File("/proc/self/status").readLines().firstOrNull { it.startsWith("VmHWM") }?.filter { it.isDigit() }?.toLongOrNull() ?: -1

    @Test
    fun runPromptSet() {
        val backendName = args.getString("backend", "cpu")
        val runs = args.getString("runs", "10").toInt()
        val model = File(context.filesDir, args.getString("model", "model.litertlm"))
        check(model.isFile) { "model missing: ${model.path}" }
        val result = JSONObject().apply {
            put("startedAt", Instant.now().toString())
            put("backendRequested", backendName)
            put("model", model.name)
            put("modelBytes", model.length())
            put("maxNewTokens", MAX_NEW)
            put("runs", JSONArray())
        }
        val out = File(context.filesDir, "spike-a-$backendName.json")
        val all = prompts()
        repeat(runs) { runIndex ->
            val run = JSONObject()
            (result.getJSONArray("runs")).put(run)
            val loadStart = System.nanoTime()
            val backend = if (backendName == "gpu") Backend.GPU() else Backend.CPU()
            val engine = Engine(EngineConfig(modelPath = model.path, backend = backend, cacheDir = context.cacheDir.path))
            try {
                engine.initialize()
                run.put("loadMs", (System.nanoTime() - loadStart) / 1e6)
                val perPrompt = JSONArray()
                run.put("prompts", perPrompt)
                all.forEach { (id, text) ->
                    perPrompt.put(timePrompt(engine, id, text))
                    out.writeText(result.toString(2))
                }
            } catch (t: Throwable) {
                run.put("error", t.toString())
                throw t
            } finally {
                run.put("peakResidentKbAfterRun", peakKb())
                engine.close()
                run.put("runIndex", runIndex + 1)
                out.writeText(result.toString(2))
            }
        }
        result.put("finishedAt", Instant.now().toString())
        out.writeText(result.toString(2))
    }

    private fun timePrompt(engine: Engine, id: String, text: String): JSONObject {
        val conversation: Conversation = engine.createConversation(ConversationConfig(samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0)))
        val sb = StringBuilder()
        var chunks = 0
        var firstMs = -1.0
        var lastMs = 0.0
        val start = System.nanoTime()
        try {
            runBlocking {
                conversation.sendMessageStream(text, mapOf("enable_thinking" to false)).take(MAX_NEW).collect { m ->
                    val piece = m.toString()
                    if (piece.isNotEmpty()) {
                        val now = (System.nanoTime() - start) / 1e6
                        if (firstMs < 0) firstMs = now
                        lastMs = now
                        chunks++
                        sb.append(piece)
                    }
                }
            }
        } finally {
            conversation.close()
        }
        val decodeSec = (lastMs - firstMs) / 1000.0
        return JSONObject().apply {
            put("id", id)
            put("ttftMs", firstMs)
            put("chunks", chunks)
            put("chunksPerSecDecode", if (chunks > 1 && decodeSec > 0) (chunks - 1) / decodeSec else JSONObject.NULL)
            put("totalMs", lastMs)
            put("textHead", sb.toString().take(400))
        }
    }

    private companion object {
        const val MAX_NEW = 256
    }
}
