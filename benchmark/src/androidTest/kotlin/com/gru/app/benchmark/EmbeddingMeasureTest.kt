package com.gru.app.benchmark

import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.ai.embedding.OnnxEmbeddingProvider
import com.gru.app.core.aiapi.EmbedKind
import com.gru.app.core.common.AppResult
import com.gru.app.core.device.AndroidDeviceMonitor
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.ModelPurpose
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.math.sqrt

private const val TAG = "EMBEDDING"
private const val CHUNKS = 200
private const val BATCH = 8
private const val READING_MS = 2000L

/** Questions of the seed set put into other languages by the agent, unreviewed; the value is the English document. */
private val OTHER_LANGUAGES =
    mapOf(
        "fr" to
            listOf(
                "Qu'est-ce qu'une variable en algèbre ?" to "algebra-basics",
                "Que se passe-t-il dans une liaison ionique ?" to "atoms-bonding",
                "Quelle est la deuxième loi de Newton ?" to "mechanics",
                "Qu'est-ce qu'une mole ?" to "reactions-moles",
            ),
        "es" to
            listOf(
                "¿Qué es una variable en álgebra?" to "algebra-basics",
                "¿Qué ocurre en un enlace iónico?" to "atoms-bonding",
                "¿Cuál es la segunda ley de Newton?" to "mechanics",
                "¿Qué es un mol?" to "reactions-moles",
            ),
        "hi" to
            listOf(
                "बीजगणित में चर क्या होता है?" to "algebra-basics",
                "आयनिक बंध में क्या होता है?" to "atoms-bonding",
                "न्यूटन का दूसरा नियम क्या है?" to "mechanics",
                "मोल क्या होता है?" to "reactions-moles",
            ),
        "en" to
            listOf(
                "What is a variable in algebra?" to "algebra-basics",
                "What happens in an ionic bond?" to "atoms-bonding",
                "What is Newton's second law?" to "mechanics",
                "What is a mole?" to "reactions-moles",
            ),
    )

/**
 * T3.5.3 and T3.5.4: indexing speed and what other languages find. Needs
 * the search model at /data/local/tmp/gru-embed.onnx and is skipped without it.
 */
class EmbeddingMeasureTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val file = File("/data/local/tmp/gru-embed.onnx")

    private val passages by lazy {
        instrumentation.context.assets
            .open("seed-docs/v1/passages.jsonl")
            .bufferedReader()
            .readLines()
            .filter { it.isNotBlank() }
            .map(::JSONObject)
    }

    private fun provider() =
        OnnxEmbeddingProvider(context, ModelCatalogue.models.first { it.asset.purpose == ModelPurpose.SEARCH }.asset) { file }

    private suspend fun OnnxEmbeddingProvider.vectors(texts: List<String>) = (embed(texts, EmbedKind.PASSAGE) as AppResult.Ok).value

    private fun cosine(
        a: FloatArray,
        b: FloatArray,
    ) = a.indices.sumOf { a[it] * b[it].toDouble() } / sqrt(a.sumOf { it * it.toDouble() } * b.sumOf { it * it.toDouble() })

    /** Indexing waits for these before every batch, so they have to answer at once (plan T3.5.3). */
    @Test
    fun heatAndPowerCanBeReadAtOnce() =
        runBlocking {
            val device = AndroidDeviceMonitor(context)
            withTimeout(READING_MS) {
                println(
                    "$TAG thermal=${device.thermalStatus.first()} powerSave=${device.powerSave.first()} " +
                        "battery=${device.batteryPercent()} charging=${device.charging()}",
                )
            }
        }

    @Test
    fun speedOneTextAtATime() =
        runBlocking {
            assumeTrue("search model not pushed", file.canRead())
            val model = provider()
            val texts = List(CHUNKS) { passages[it % passages.size].getString("text") }
            val tokens = texts.sumOf { model.countTokens(it) } / CHUNKS
            var start = System.nanoTime()
            model.vectors(texts.take(1))
            println("$TAG firstMs=${(System.nanoTime() - start) / 1_000_000}")
            start = System.nanoTime()
            texts.chunked(BATCH).forEach { model.vectors(it) }
            val seconds = (System.nanoTime() - start) / 1e9
            println("$TAG single chunks=$CHUNKS meanTokens=$tokens perSecond=${(CHUNKS / seconds).toInt()}")
            model.release()
        }

    @Test
    fun questionsInOtherLanguages() =
        runBlocking {
            assumeTrue("search model not pushed", file.canRead())
            val model = provider()
            val stored = model.vectors(passages.map { it.getString("text") })
            OTHER_LANGUAGES.forEach { (language, questions) ->
                val asked = model.vectors(questions.map { it.first })
                var right = 0
                val best =
                    asked.mapIndexed { i, q ->
                        val scores = stored.map { cosine(q, it) }
                        val top = scores.indices.maxBy { scores[it] }
                        if (passages[top].getString("docId") == questions[i].second) right++
                        scores[top]
                    }
                println("$TAG language=$language rightDocument=$right/${questions.size} meanTopSimilarity=${best.average()}")
            }
            model.release()
        }
}
