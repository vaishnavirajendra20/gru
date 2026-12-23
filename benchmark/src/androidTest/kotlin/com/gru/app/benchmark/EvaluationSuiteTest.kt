package com.gru.app.benchmark

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Debug
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.ai.embedding.OnnxEmbeddingProvider
import com.gru.app.ai.litert.LiteRtLanguageModelProvider
import com.gru.app.ai.ocr.PaddleOcrProvider
import com.gru.app.core.common.AndroidDispatchers
import com.gru.app.core.common.AppResult
import com.gru.app.core.common.ContentFreeLogger
import com.gru.app.core.common.SystemClock
import com.gru.app.core.common.UuidGenerator
import com.gru.app.core.database.ChunkContext
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.ImportStore
import com.gru.app.core.database.VectorStore
import com.gru.app.core.ingestion.AndroidDerivedPdf
import com.gru.app.core.ingestion.AndroidPageImages
import com.gru.app.core.ingestion.Chunker
import com.gru.app.core.ingestion.DocumentImporter
import com.gru.app.core.ingestion.DocxParser
import com.gru.app.core.ingestion.ImageParser
import com.gru.app.core.ingestion.ImportPipeline
import com.gru.app.core.ingestion.ImportRequest
import com.gru.app.core.ingestion.ImportScheduler
import com.gru.app.core.ingestion.ImportServices
import com.gru.app.core.ingestion.ImportSources
import com.gru.app.core.ingestion.PageReader
import com.gru.app.core.ingestion.PdfBoxOutliner
import com.gru.app.core.ingestion.PdfBoxTextExtractor
import com.gru.app.core.ingestion.PdfParser
import com.gru.app.core.ingestion.SlidesParser
import com.gru.app.core.ingestion.Structures
import com.gru.app.core.ingestion.TextParser
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.model.SearchHit
import com.gru.app.core.reliability.PromptRunner
import com.gru.app.core.reliability.ReliabilityMetrics
import com.gru.app.core.reliability.StructuredGenerator
import com.gru.app.core.retrieval.ContextAssembler
import com.gru.app.core.retrieval.EmbeddingIndexer
import com.gru.app.core.retrieval.FlatVectorIndex
import com.gru.app.core.retrieval.GroundedAnswerer
import com.gru.app.core.retrieval.GroundedResult
import com.gru.app.core.retrieval.HybridRetriever
import com.gru.app.core.retrieval.KeywordRetriever
import com.gru.app.core.retrieval.RoutedRetriever
import com.gru.app.core.retrieval.vectorKey
import com.gru.app.core.storage.FileStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

private const val TAG = "SUITE"
private const val RANKED = 10

/** A chunk belongs to a passage when this much of it is in that passage; recognised text is never exact. */
private const val SHARED = 0.6

private const val PAGE_WIDTH = 1240
private const val PAGE_HEIGHT = 1754
private const val TEXT_SIZE = 34f
private const val MARGIN = 80f
private const val LINE = 52f
private const val SHORTEST_WORD = 4

private val TOKENS = Regex("""\p{N}+(?:[.,]\p{N}+)*|\p{L}+""")

/**
 * T3.10: the app's own import, search and answering on the seed library, in every file format it takes. Run by
 * `tools/eval_full.py`, which scores the printed predictions; skipped without the models under /data/local/tmp.
 * With the argument `answers=false` only retrieval is run.
 */
class EvaluationSuiteTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val answers = InstrumentationRegistry.getArguments().getString("answers") != "false"
    private val embedding = File("/data/local/tmp/gru-embed.onnx")
    private val language = File("/data/local/tmp/gru-model.litertlm")
    private val detector = File("/data/local/tmp/gru-det.onnx")
    private val recogniser = File("/data/local/tmp/gru-rec.onnx")
    private val documents = DocumentStore.open(context)
    private val files = FileStore(File(context.filesDir, "suite"))
    private val passages = lines("seed-docs/v1/passages.jsonl")
    private var peakPss = 0L

    @Test
    fun run() =
        runBlocking {
            assumeTrue("models not pushed", listOf(embedding, detector, recogniser).all { it.canRead() })
            val assets = ModelCatalogue.models.map { it.asset }
            val embedder = OnnxEmbeddingProvider(context, assets.first { it.purpose == ModelPurpose.SEARCH }) { embedding }
            val started = android.os.SystemClock.elapsedRealtime()
            val ids = importLibrary(embedder)
            val vectors = VectorStore.open(context)
            EmbeddingIndexer(vectors, embedder, CoroutineScope(Dispatchers.Default)).update().join()
            val importMs = android.os.SystemClock.elapsedRealtime() - started
            sample()

            val keyword = KeywordRetriever(documents)
            val hybrid = HybridRetriever(keyword, embedder, FlatVectorIndex(vectors, { embedder.vectorKey }), vectors)
            val questions =
                listOf("seed-retrieval", "seed-library", "seed-grounded").associateWith { lines("$it/v1/questions.jsonl") }
            val predictions = LinkedHashMap<String, JSONObject>()
            val searches = mutableListOf<Long>()
            hybrid.search("warm up")
            for (question in questions.values.flatten()) {
                val begin = System.nanoTime()
                val hits = hybrid.search(question.getString("question"), limit = RANKED)
                searches += (System.nanoTime() - begin) / 1_000_000
                predictions[question.getString("id")] =
                    JSONObject().put("id", question.getString("id")).put("ranked", JSONArray(ranked(hits)))
            }
            sample()
            val replies =
                if (answers) {
                    answer(
                        RoutedRetriever(hybrid, keyword, ChunkContext.open(context), documents),
                        questions,
                        predictions,
                    )
                } else {
                    emptyList()
                }

            predictions.values.forEach { println("$TAG prediction $it") }
            val database = context.getDatabasePath("x").parentFile
            val resources =
                JSONObject()
                    .put("documents", ids.size)
                    .put("importAndEmbedMs", importMs)
                    .put("searchMsP50", percentile(searches, 50))
                    .put("searchMsP90", percentile(searches, 90))
                    .put("answerMsP50", percentile(replies, 50))
                    .put("peakPssKb", peakPss)
                    .put("databaseBytes", bytes(File(context.filesDir, "database")) + bytes(database))
                    .put("documentBytes", bytes(File(context.filesDir, "suite")))
            println("$TAG resources $resources")
            ids.forEach { documents.delete(it) }
            File(context.filesDir, "suite").deleteRecursively()
            embedder.release()
        }

    /** Imports one file of each kind through the app's own pipeline. */
    private suspend fun importLibrary(embedder: OnnxEmbeddingProvider): List<String> {
        documents.documents().forEach { documents.delete(it.id) }
        files.ensureLayout()
        val folder = "seed-library/v1/documents"
        val sources = mutableMapOf<String, ByteArray>()
        val requests =
            checkNotNull(instrumentation.context.assets.list(folder)).map { name ->
                val bytes =
                    instrumentation.context.assets
                        .open("$folder/$name")
                        .use { it.readBytes() }
                if (name.endsWith(".scan.txt")) {
                    val pages = String(bytes).split("\n\n").filter { it.isNotBlank() }
                    val keys = pages.mapIndexed { i, text -> "$name#$i".also { sources[it] = picture(text) } }
                    ImportRequest(name.removeSuffix(".scan.txt") + ".png", keys)
                } else {
                    sources[name] = bytes
                    ImportRequest(name, listOf(name))
                }
            }
        val jobs = ImportStore.open(context)
        val services = ImportServices(AndroidDispatchers(), SystemClock, UuidGenerator, ContentFreeLogger {})
        val opened =
            object : ImportSources {
                override fun open(source: String) = ByteArrayInputStream(sources.getValue(source))
            }
        val ocr = PaddleOcrProvider(context, detectorFile = { detector }, readerFile = { recogniser })
        val pipeline =
            ImportPipeline(
                documents,
                jobs,
                files,
                opened,
                listOf(PdfParser(PdfBoxTextExtractor(context)), ImageParser(), TextParser(), DocxParser(), SlidesParser()),
                AndroidDerivedPdf(),
                PageReader(AndroidPageImages(files), ocr),
                Structures(documents, files, PdfBoxOutliner(context)),
                Chunker(count = embedder::countTokens),
                services,
            )
        val queued = mutableListOf<String>()
        val scheduler =
            object : ImportScheduler {
                override fun enqueue(documentId: String) {
                    queued += documentId
                }

                override fun cancel(documentId: String) = Unit
            }
        DocumentImporter(documents, jobs, pipeline, scheduler, CoroutineScope(Dispatchers.Default), services).import(requests).join()
        queued.forEach { pipeline.run(it) }
        ocr.release()
        val states = documents.documents().associate { it.title to it.state }
        assertEquals(states.keys.associateWith { DocumentState.READY }, states)
        assertEquals(requests.size, states.size)
        return queued
    }

    private fun picture(text: String): ByteArray {
        val bitmap = Bitmap.createBitmap(PAGE_WIDTH, PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { drawColor(Color.WHITE) }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = TEXT_SIZE }
        var line = ""
        var y = MARGIN + LINE
        for (word in text.split(' ')) {
            val longer = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(longer) > PAGE_WIDTH - 2 * MARGIN) {
                canvas.drawText(line, MARGIN, y, paint)
                y += LINE
                line = word
            } else {
                line = longer
            }
        }
        canvas.drawText(line, MARGIN, y, paint)
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    /** Answers a fixed share of the questions; returns the milliseconds each took. */
    private suspend fun answer(
        router: RoutedRetriever,
        questions: Map<String, List<JSONObject>>,
        predictions: Map<String, JSONObject>,
    ): List<Long> {
        check(language.canRead()) { "language model not pushed" }
        val provider = LiteRtLanguageModelProvider(context.cacheDir, AndroidDispatchers())
        val asset = ModelCatalogue.models.map { it.asset }.first { it.purpose == ModelPurpose.LANGUAGE }
        check(provider.load(asset, language, LoadConfig(contextLength = 2048)) is AppResult.Ok)
        val chunks = ChunkContext.open(context)
        val metrics = ReliabilityMetrics()
        val answerer =
            GroundedAnswerer(
                router::retrieve,
                StructuredGenerator(PromptRunner(provider), metrics),
                { provider.capabilities()?.modelId },
                metrics,
                ContextAssembler({ id, at -> chunks.neighbours(id, at) }, { 2048 }) {
                    (provider.countTokens(it) as AppResult.Ok).value
                },
            )
        val seed = questions.getValue("seed-retrieval")
        val answerable = seed.filterNot { it.getBoolean("mustAbstain") }
        val chosen =
            List(30) { answerable[it * answerable.size / 30] } + seed.filter { it.getBoolean("mustAbstain") } +
                questions.getValue("seed-library") + questions.getValue("seed-grounded")
        val times =
            chosen.map { question ->
                val begin = android.os.SystemClock.elapsedRealtime()
                val result = answerer.answer(question.getString("question"))
                val took = android.os.SystemClock.elapsedRealtime() - begin
                record(predictions.getValue(question.getString("id")), question, result)
                sample()
                took
            }
        provider.unload()
        return times
    }

    private fun record(
        prediction: JSONObject,
        question: JSONObject,
        result: GroundedResult,
    ) {
        val answered = result as? GroundedResult.Answered
        prediction.put("answered", answered != null).put("abstained", answered == null).put("result", result.javaClass.simpleName)
        if (answered == null) return
        prediction.put("answer", answered.text).put("cited", JSONArray(ranked(answered.citations.map { it.hit })))
        val expected = question.optJSONArray("expectedPassageIds") ?: JSONArray()
        val gold = (0 until expected.length()).joinToString(" ") { passage(expected.getString(it)) }
        // Judged against the right passages, not the ones the model chose to cite.
        val source = tokens(gold)
        // A formula such as "P = VI" has no long word or number, so then every part of it is looked for.
        val all = tokens(answered.text)
        val words = all.filter { it.length >= SHORTEST_WORD || it.first().isDigit() }.ifEmpty { all }
        prediction.put("grounded", words.isNotEmpty() && words.count { it in source } * 2 >= words.size)
    }

    private fun passage(id: String) = passages.first { it.getString("id") == id }.getString("text")

    private fun tokens(text: String) = TOKENS.findAll(text.lowercase()).map { it.value }.toList()

    /** The passages the hits come from, best first, each once. A chunk that is no passage, such as a heading, keeps its own name. */
    private fun ranked(hits: List<SearchHit>): List<String> {
        val known = passages.associate { it.getString("id") to tokens(it.getString("text")).toSet() }
        return hits
            .map { hit ->
                val words = tokens(hit.chunk.text)
                val best = known.maxBy { (_, held) -> words.count { it in held } }
                val share = words.count { it in best.value }.toDouble() / words.size.coerceAtLeast(1)
                if (share >= SHARED) best.key else "other:${hit.chunk.documentId}:${hit.chunk.position}"
            }.distinct()
    }

    private fun sample() {
        peakPss = maxOf(peakPss, Debug.getPss())
    }

    private fun percentile(
        values: List<Long>,
        at: Int,
    ): Long = if (values.isEmpty()) 0 else values.sorted()[(values.size - 1) * at / 100]

    private fun bytes(folder: File?): Long = folder?.walkTopDown()?.filter { it.isFile }?.sumOf { it.length() } ?: 0

    private fun lines(path: String): List<JSONObject> =
        instrumentation.context.assets
            .open(path)
            .bufferedReader()
            .readLines()
            .filter { it.isNotBlank() }
            .map(::JSONObject)
}
