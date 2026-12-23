package com.gru.app.benchmark

import android.os.Debug
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.ai.embedding.OnnxEmbeddingProvider
import com.gru.app.core.aiapi.EmbedKind
import com.gru.app.core.common.AppResult
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.VectorStore
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.model.SearchHit
import com.gru.app.core.retrieval.EmbeddingIndexer
import com.gru.app.core.retrieval.FlatVectorIndex
import com.gru.app.core.retrieval.HybridRetriever
import com.gru.app.core.retrieval.IndexStatus
import com.gru.app.core.retrieval.KeywordRetriever
import com.gru.app.core.retrieval.vectorKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.math.sqrt

private const val PREFIX = "seed-"
private const val TAG = "RETRIEVAL"

/**
 * T2.13.3: keyword, vector and hybrid search on the seed set, with one passage as one page. Needs the search model
 * at /data/local/tmp/gru-embed.onnx and is skipped without it.
 */
class RetrievalComparisonTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun compareOnTheSeedSet() =
        runBlocking {
            val file = File("/data/local/tmp/gru-embed.onnx")
            assumeTrue("search model not pushed", file.canRead())
            val context = instrumentation.targetContext
            val documents = DocumentStore.open(context)
            val vectors = VectorStore.open(context)
            val asset = ModelCatalogue.models.first { it.asset.purpose == ModelPurpose.SEARCH }.asset
            val pssBefore = Debug.getPss()
            val provider = OnnxEmbeddingProvider(context, asset) { file }
            checkAgainstTheReference(provider)

            val pageOf = load(documents)
            val indexer = EmbeddingIndexer(vectors, provider, CoroutineScope(Dispatchers.Default))
            val started = SystemClock.elapsedRealtime()
            indexer.update().join()
            val indexMs = SystemClock.elapsedRealtime() - started
            assertEquals(IndexStatus.Ready, indexer.status.value)
            val pssLoaded = Debug.getPss()

            val keyword = KeywordRetriever(documents)
            val hybrid = HybridRetriever(keyword, provider, FlatVectorIndex(vectors, { provider.vectorKey }), vectors)
            val systems: Map<String, suspend (String) -> List<SearchHit>> =
                mapOf(
                    "keyword" to { q -> keyword.search(q, limit = 10) },
                    "vector" to { q -> hybrid.similar(q, limit = 10, floor = -1f) },
                    "hybrid" to { q -> hybrid.search(q, limit = 10) },
                )
            val questions = asset("seed-retrieval/v1/questions.jsonl")
            println("$TAG passages=${pageOf.size} indexMs=$indexMs pssKb=${pssLoaded - pssBefore}")
            for ((name, search) in systems) {
                val ranks = mutableListOf<Int>()
                var nanos = 0L
                for (question in questions.filterNot { it.getBoolean("mustAbstain") }) {
                    val expected = question.getJSONArray("expectedPassageIds")
                    val wanted = (0 until expected.length()).map { pageOf.getValue(expected.getString(it)) }
                    val begin = System.nanoTime()
                    val found = search(question.getString("question"))
                    nanos += System.nanoTime() - begin
                    ranks += found.indexOfFirst { it.chunk.documentId to it.chunk.page in wanted } + 1
                }

                fun within(k: Int) = ranks.count { it in 1..k }.toDouble() / ranks.size
                val mrr = ranks.sumOf { if (it == 0) 0.0 else 1.0 / it } / ranks.size
                println(
                    "$TAG $name n=${ranks.size} r1=${within(1)} r3=${within(3)} r5=${within(5)} mrr=$mrr " +
                        "ms=${nanos / 1e6 / ranks.size}",
                )
            }
            // How well a similarity floor separates questions the files answer from those they do not.
            val top =
                questions.groupBy({ it.getBoolean("mustAbstain") }) {
                    hybrid.similar(it.getString("question"), limit = 1, floor = -1f).single().score
                }
            top.forEach { (abstain, scores) ->
                val sorted = scores.sorted()
                println(
                    "$TAG top abstain=$abstain n=${sorted.size} min=${sorted.first()} " +
                        "median=${sorted[sorted.size / 2]} max=${sorted.last()}",
                )
            }
            documents.documents().filter { it.id.startsWith(PREFIX) }.forEach { documents.delete(it.id) }
            provider.release()
        }

    /** The app's tokenizer and runtime must give the vectors the model gives on the host. */
    private suspend fun checkAgainstTheReference(provider: OnnxEmbeddingProvider) {
        val cases =
            JSONArray(
                instrumentation.context.assets
                    .open("embedding-reference.json")
                    .bufferedReader()
                    .readText(),
            )
        for (i in 0 until cases.length()) {
            val case = cases.getJSONObject(i)
            val made = provider.embed(listOf(case.getString("text")), EmbedKind.PASSAGE) as AppResult.Ok
            val wanted = case.getJSONArray("vector")
            var dot = 0.0
            var length = 0.0
            made.value.single().forEachIndexed { d, v ->
                dot += v * wanted.getDouble(d)
                length += v * v
            }
            println("$TAG parity cosine=${dot / sqrt(length)}")
            assertTrue("vector differs from the reference", dot / sqrt(length) > 0.99)
        }
    }

    private suspend fun load(documents: DocumentStore): Map<String, Pair<String, Int>> {
        val pageOf = mutableMapOf<String, Pair<String, Int>>()
        documents.documents().filter { it.id.startsWith(PREFIX) }.forEach { documents.delete(it.id) }
        asset("seed-docs/v1/passages.jsonl").groupBy { it.getString("docId") }.forEach { (docId, passages) ->
            val id = PREFIX + docId
            documents.insert(Document(id, docId, id, 1, 1, DocumentState.READY, passages.size, passages.size))
            documents.replaceChunks(
                id,
                passages.mapIndexed { i, passage ->
                    pageOf[passage.getString("id")] = id to i + 1
                    DocumentChunk(id, i + 1, i, passage.getString("title"), passage.getString("text"))
                },
            )
        }
        return pageOf
    }

    private fun asset(name: String) =
        instrumentation.context.assets
            .open(name)
            .bufferedReader()
            .readLines()
            .filter { it.isNotBlank() }
            .map(::JSONObject)
}
