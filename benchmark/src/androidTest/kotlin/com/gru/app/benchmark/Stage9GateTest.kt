package com.gru.app.benchmark

import android.os.Debug
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.ai.litert.LiteRtLanguageModelProvider
import com.gru.app.ai.speech.SystemSpeechProvider
import com.gru.app.ai.speech.WhisperRecognitionProvider
import com.gru.app.core.aiapi.AudioChunk
import com.gru.app.core.aiapi.SpeechEvent
import com.gru.app.core.aiapi.TranscriptEvent
import com.gru.app.core.common.AndroidDispatchers
import com.gru.app.core.common.AppResult
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.diagram.Extractor
import com.gru.app.core.diagram.Found
import com.gru.app.core.diagram.ModelLinks
import com.gru.app.core.diagram.Passage
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.reliability.PromptRunner
import com.gru.app.core.reliability.ReliabilityMetrics
import com.gru.app.core.reliability.StructuredGenerator
import com.gru.app.core.retrieval.GroundedAnswerer
import com.gru.app.core.retrieval.GroundedResult
import com.gru.app.core.retrieval.KeywordRetriever
import com.gru.app.core.retrieval.Retrieval
import com.gru.app.core.retrieval.Route
import com.gru.app.core.voice.SpeechText
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val TAG = "STAGE9"
private const val HEADER = 44
private const val DOC = "stage9-"
private const val TIMEOUT = 120_000L

/** A term as it is compared: lower case, without a plural ending. */
private fun key(term: String) = term.lowercase().replace(Regex("(?<=[a-z]{3})s\\b"), "").trim()

/**
 * Stage 9 measurements on a device. Links: the small question-writing model at /data/local/tmp/gru-questions.litertlm
 * reads the seed documents. Spoken question: the tutor model at /data/local/tmp/gru-model.litertlm and the speech
 * files and recordings of `tools/push_speech_check.py`. Each skips without its files. Lines are printed to be read.
 */
class Stage9GateTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    private fun asset(path: String) =
        instrumentation.context.assets
            .open(path)
            .bufferedReader()
            .use { it.readText() }

    private fun passages(document: String) =
        asset("seed-docs/v1/documents/$document.md")
            .split("\n\n")
            .filterNot { it.startsWith("#") }
            .mapIndexed { index, paragraph -> Passage(document, 1, "$document-$index", paragraph.trim()) }

    private fun matches(
        found: Found,
        label: JSONObject,
    ) = found.relation.name.lowercase() == label.getString("relation") &&
        key(label.getString("from")) in key(found.from) &&
        key(label.getString("to")) in key(found.to)

    @Test
    fun linksTheSmallModelAdds() =
        runBlocking {
            val model = File("/data/local/tmp/gru-questions.litertlm")
            assumeTrue("no model pushed", model.canRead())
            val provider = LiteRtLanguageModelProvider(context.cacheDir, AndroidDispatchers())
            val asset = ModelCatalogue.models.first { it.asset.purpose == ModelPurpose.QUESTIONS }.asset
            check(provider.load(asset, model, LoadConfig(contextLength = 2048)) is AppResult.Ok) { "load failed" }
            val links = ModelLinks(StructuredGenerator(PromptRunner(provider)))
            val labels = asset("diagram/v1/relations.jsonl").lines().filter(String::isNotBlank).map(::JSONObject)
            var kept = 0
            var right = 0
            var new = 0
            var asked = 0
            val started = SystemClock.elapsedRealtime()
            for (document in labels.map { it.getString("document") }.distinct()) {
                val passages = passages(document).take(6)
                asked += passages.size
                val rules =
                    Extractor
                        .read(passages)
                        .links
                        .map { key(it.from) to key(it.to) }
                        .toSet()
                for (link in links.read(passages)) {
                    val good = labels.any { it.getString("document") == document && matches(link, it) }
                    kept++
                    if (good) right++
                    if ((key(link.from) to key(link.to)) !in rules) new++
                    println("$TAG link right=$good ${link.from} | ${link.relation} | ${link.to}")
                }
            }
            val seconds = (SystemClock.elapsedRealtime() - started) / 1000
            println("$TAG links passages=$asked kept=$kept matchingLabels=$right notFoundByRules=$new seconds=$seconds")
            println("$TAG peakPssKb=${Debug.getPss()}")
            provider.unload()
        }

    private fun recording(file: File): AudioChunk {
        val bytes = file.readBytes()
        val data = ByteBuffer.wrap(bytes, HEADER, bytes.size - HEADER).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        return AudioChunk(ShortArray(data.remaining()).also { data.get(it) }, 16_000)
    }

    /** A recorded question is written down, answered from a file, and the answer read aloud (plan T9.10.2). */
    @Test
    fun aSpokenQuestionIsAnsweredAndReadBack() =
        runBlocking {
            val model = File("/data/local/tmp/gru-model.litertlm")
            val speech = File("/data/local/tmp/gru-speech")
            val question = File(speech, "david-00.wav")
            assumeTrue("files not pushed", model.canRead() && question.canRead())
            val documents = DocumentStore.open(context)
            val id = DOC + "mechanics"
            documents.insert(Document(id, id, id, 1, 1, DocumentState.READY, 1, 1))
            documents.replaceChunks(id, passages("mechanics").mapIndexed { i, p -> DocumentChunk(id, 1, i, null, p.text) })

            val recognizer =
                WhisperRecognitionProvider(
                    context,
                    encoderFile = { File(speech, "encoder.onnx") },
                    decoderFile = { File(speech, "decoder.onnx") },
                )
            var mark = SystemClock.elapsedRealtime()
            val heard = recognizer.transcribe(flowOf(recording(question))).toList().last() as TranscriptEvent.Final
            println("$TAG heard ms=${SystemClock.elapsedRealtime() - mark} text=${heard.text.raw}")

            val provider = LiteRtLanguageModelProvider(context.cacheDir, AndroidDispatchers())
            val asset = ModelCatalogue.models.first { it.asset.purpose == ModelPurpose.LANGUAGE }.asset
            check(provider.load(asset, model, LoadConfig(contextLength = 2048)) is AppResult.Ok) { "load failed" }
            val answerer =
                GroundedAnswerer(
                    { query, scope -> Retrieval(Route.CONCEPT, KeywordRetriever(documents).search(query, filter = scope.filter)) },
                    StructuredGenerator(PromptRunner(provider)),
                    { provider.capabilities()?.modelId },
                    ReliabilityMetrics(),
                )
            mark = SystemClock.elapsedRealtime()
            val result = answerer.answer(heard.text.raw, RetrievalScope.of(id))
            val said = (result as? GroundedResult.Answered)?.text ?: "I could not find that in the file."
            println("$TAG answered ms=${SystemClock.elapsedRealtime() - mark} result=${result.javaClass.simpleName} text=$said")
            provider.unload()

            val voice = SystemSpeechProvider(context)
            mark = SystemClock.elapsedRealtime()
            val events = withTimeout(TIMEOUT) { voice.speak(SpeechText.prepare(said), null, 1f).toList() }
            println("$TAG spoken ms=${SystemClock.elapsedRealtime() - mark} end=${events.last() == SpeechEvent.Finished}")
            documents.delete(id)
        }
}
