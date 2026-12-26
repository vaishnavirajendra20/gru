package com.gru.app.benchmark

import android.os.Debug
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.ai.embedding.OnnxEmbeddingProvider
import com.gru.app.core.aiapi.EmbedKind
import com.gru.app.core.common.AppResult
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.VectorStore
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.model.SearchFilter
import com.gru.app.core.retrieval.EmbeddingIndexer
import com.gru.app.core.retrieval.FlatVectorIndex
import com.gru.app.core.retrieval.KeywordRetriever
import com.gru.app.core.retrieval.quantize
import com.gru.app.core.retrieval.vectorKey
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.random.Random

private const val TAG = "LOAD"
private const val DOCUMENTS = 20
private const val PAGES = 125
private const val PER_PAGE = 4
private const val WORDS = 90
private const val KEYWORD_TARGET_MS = 300L
private const val ID = "load-"

/**
 * A large library, 10,000 passages on 2,500 pages, made and measured on the device (plan Parts 11.3 and 11.4): how
 * long searches take, what it takes on disk for every 100 pages, what memory it needs, and whether that stays level
 * when the same work is done again and again. With the search model at /data/local/tmp/gru-embed.onnx the indexing
 * speed and a query's own vector are measured too. Lines are printed to be read.
 */
@RunWith(AndroidJUnit4::class)
class LibraryLoadTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val documents = DocumentStore.open(context)
    private val vectors = VectorStore.open(context)
    private val random = Random(SEED)
    private val vocabulary =
        (
            "force mass momentum energy work power wave light lens charge current field voltage resistance atom mole " +
                "reaction acid base salt bond orbit gas pressure volume heat entropy vector matrix function limit " +
                "derivative integral series circle triangle angle probability sample mean motion velocity speed " +
                "frequency period amplitude density solution equation constant variable unit measure change rate"
        ).split(" ")

    private fun sentence() = List(WORDS) { vocabulary[random.nextInt(vocabulary.size)] }.joinToString(" ")

    private fun said(line: String) {
        Log.i(TAG, line)
    }

    private fun database(): Long {
        val folder = context.filesDir.walk().filter { it.isFile && it.name.startsWith("gru.db") }
        return folder.sumOf(File::length)
    }

    private fun memory(): Long {
        Runtime.getRuntime().gc()
        return Debug.getPss() / KB
    }

    private suspend fun timed(work: suspend () -> Unit): Long {
        val from = SystemClock.elapsedRealtimeNanos()
        work()
        return (SystemClock.elapsedRealtimeNanos() - from) / NANOS_PER_MS
    }

    private fun spread(times: List<Long>): String {
        val sorted = times.sorted()
        return "p50 ${sorted[sorted.size / 2]} ms, p95 ${sorted[sorted.size * P95 / PERCENT]} ms, max ${sorted.last()} ms"
    }

    @Test
    fun aLargeLibraryStaysQuickAndItsSizeIsKnown() =
        runBlocking {
            documents.documents().filter { it.id.startsWith(ID) }.forEach { documents.delete(it.id) }
            val before = database()
            said("memory before: ${memory()} MB")
            said("made in ${timed { fill() } / 1000} s: ${DOCUMENTS * PAGES} pages, ${DOCUMENTS * PAGES * PER_PAGE} passages")
            val text = database() - before
            said("text and word index: ${text / KB / KB} MB, ${text * HUNDRED / (DOCUMENTS * PAGES) / KB} KB per 100 pages")

            val keyword = KeywordRetriever(documents)
            val queries = List(QUERIES) { "${vocabulary[random.nextInt(vocabulary.size)]} ${vocabulary[it]}" }
            val words = queries.map { query -> timed { keyword.search(query) } }
            said("keyword search: ${spread(words)}")
            val level = memory()
            repeat(ROUNDS) { queries.forEach { keyword.search(it) } }
            said("memory after ${ROUNDS * QUERIES} more searches: ${memory()} MB, was $level MB")

            meaning(queries, text)
            assertTrue("keyword search is over its target: ${spread(words)}", words.sorted()[words.size / 2] <= KEYWORD_TARGET_MS)
            val freed = database()
            documents.documents().filter { it.id.startsWith(ID) }.forEach { documents.delete(it.id) }
            said("after deleting the files: ${database() / KB / KB} MB on disk, was ${freed / KB / KB} MB")
        }

    private suspend fun fill() {
        repeat(DOCUMENTS) { number ->
            val id = "$ID$number"
            val title = "Load $number"
            documents.insert(Document(id, title, "$number".padStart(HASH, '0'), 1, 0, DocumentState.READY, PAGES * PER_PAGE))
            val chunks = mutableListOf<DocumentChunk>()
            repeat(PAGES) { page ->
                val passages = List(PER_PAGE) { sentence() }
                documents.addPage(DocumentPage(id, page + 1, passages.joinToString("\n\n")))
                passages.forEachIndexed { at, passage ->
                    chunks += DocumentChunk(id, page + 1, page * PER_PAGE + at, null, passage, "$id-$page-$at")
                }
            }
            documents.replaceChunks(id, chunks)
        }
    }

    /** Vectors: really made for a sample, to find the speed; random ones for the rest, which search just as slowly. */
    private suspend fun meaning(
        queries: List<String>,
        text: Long,
    ) {
        val file = File("/data/local/tmp/gru-embed.onnx")
        if (!file.canRead()) return said("search model: absent")
        val asset = ModelCatalogue.models.first { it.asset.purpose == ModelPurpose.SEARCH }.asset
        val model = OnnxEmbeddingProvider(context, asset) { file }
        val sample = List(SAMPLE) { sentence() }
        val took = timed { sample.chunked(BATCH).forEach { model.embed(it, EmbedKind.PASSAGE) } }
        said("indexing: ${SAMPLE * 1000L / took.coerceAtLeast(1)} passages a second on $SAMPLE passages")
        val own = queries.map { query -> timed { model.embed(listOf(query), EmbedKind.QUERY) } }
        said("a query's vector: ${spread(own)}")

        val key = model.vectorKey
        val at = database()
        var left = DOCUMENTS * PAGES * PER_PAGE
        while (left > 0) {
            val pending = vectors.pending(key, BATCH_SAVE)
            if (pending.isEmpty()) break
            pending.forEach { chunk ->
                vectors.save(chunk.id, key, quantize(FloatArray(model.dimensions) { random.nextFloat() - HALF }))
            }
            left -= pending.size
        }
        val added = database() - at
        said("vectors: ${added / KB / KB} MB, ${added * HUNDRED / (DOCUMENTS * PAGES) / KB} KB per 100 pages")
        said("all derived and text: ${(text + added) / KB / KB} MB")
        val index = FlatVectorIndex(vectors, { key })
        val asked = (model.embed(listOf(queries.first()), EmbedKind.QUERY) as AppResult.Ok).value.single()
        val scans = List(SCANS) { timed { index.nearest(asked, SearchFilter(), NEAREST) } }
        said("vector search over every passage: ${spread(scans)}")
        said("memory with the search model: ${memory()} MB")
        model.release()
        said("memory after releasing it: ${memory()} MB")
    }

    private companion object {
        const val SEED = 11
        const val QUERIES = 40
        const val ROUNDS = 5
        const val SAMPLE = 200
        const val BATCH = 8
        const val BATCH_SAVE = 500
        const val SCANS = 10
        const val NEAREST = 20
        const val HASH = 64
        const val KB = 1024L
        const val HUNDRED = 100L
        const val NANOS_PER_MS = 1_000_000L
        const val P95 = 95
        const val PERCENT = 100
        const val HALF = 0.5f
    }
}
