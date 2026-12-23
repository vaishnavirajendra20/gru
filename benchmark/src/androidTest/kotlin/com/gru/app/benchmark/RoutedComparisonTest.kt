package com.gru.app.benchmark

import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.ai.embedding.OnnxEmbeddingProvider
import com.gru.app.core.database.ChunkContext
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
import com.gru.app.core.retrieval.KeywordRetriever
import com.gru.app.core.retrieval.RoutedRetriever
import com.gru.app.core.retrieval.vectorKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

private const val PREFIX = "routes-"
private const val TAG = "ROUTES"
private const val OFFERED = 4

/**
 * T3.7: for each route of the seed-routes set, how many of the answering passages are among the four offered, by the
 * single paths, by hybrid search and by routed retrieval, with the time each takes. Needs the search model at
 * /data/local/tmp/gru-embed.onnx and is skipped without it.
 */
class RoutedComparisonTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun compareByRoute() =
        runBlocking {
            val file = File("/data/local/tmp/gru-embed.onnx")
            assumeTrue("search model not pushed", file.canRead())
            val context = instrumentation.targetContext
            val documents = DocumentStore.open(context)
            val vectors = VectorStore.open(context)
            val asset = ModelCatalogue.models.first { it.asset.purpose == ModelPurpose.SEARCH }.asset
            val provider = OnnxEmbeddingProvider(context, asset) { file }
            val pageOf = load(documents)
            EmbeddingIndexer(vectors, provider, CoroutineScope(Dispatchers.Default)).update().join()

            val keyword = KeywordRetriever(documents)
            val hybrid = HybridRetriever(keyword, provider, FlatVectorIndex(vectors, { provider.vectorKey }), vectors)
            val routed = RoutedRetriever(hybrid, keyword, ChunkContext.open(context), documents)
            val systems: Map<String, suspend (String) -> List<SearchHit>> =
                mapOf(
                    "keyword" to { q -> keyword.search(q, limit = OFFERED) },
                    "vector" to { q -> hybrid.similar(q, limit = OFFERED) },
                    "hybrid" to { q -> hybrid.search(q, limit = OFFERED) },
                    "routed" to { q -> routed.retrieve(q).hits },
                )
            val byRoute =
                lines("seed-routes/v1/questions.jsonl")
                    .filter { it.getJSONArray("expectedPassageIds").length() > 0 }
                    .groupBy { it.getString("route") }
            // The first search loads the model; it is not one of the times.
            hybrid.search("warm up")
            for ((route, questions) in byRoute) {
                for ((name, search) in systems) {
                    var found = 0.0
                    var all = 0
                    var nanos = 0L
                    for (question in questions) {
                        val expected = question.getJSONArray("expectedPassageIds")
                        val wanted = (0 until expected.length()).map { pageOf.getValue(expected.getString(it)) }
                        val begin = System.nanoTime()
                        val pages = search(question.getString("question")).map { it.chunk.documentId to it.chunk.page }
                        nanos += System.nanoTime() - begin
                        val share = wanted.count { it in pages }.toDouble() / wanted.size
                        found += share
                        if (share == 1.0) all++
                    }
                    println(
                        "$TAG $route $name n=${questions.size} recall=${found / questions.size} " +
                            "complete=$all ms=${nanos / 1e6 / questions.size}",
                    )
                }
            }
            documents.documents().filter { it.id.startsWith(PREFIX) }.forEach { documents.delete(it.id) }
            provider.release()
        }

    private suspend fun load(documents: DocumentStore): Map<String, Pair<String, Int>> {
        val pageOf = mutableMapOf<String, Pair<String, Int>>()
        documents.documents().forEach { documents.delete(it.id) }
        lines("seed-docs/v1/passages.jsonl").groupBy { it.getString("docId") }.forEach { (docId, passages) ->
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

    private fun lines(path: String): List<JSONObject> =
        instrumentation.context.assets
            .open(path)
            .bufferedReader()
            .readLines()
            .filter { it.isNotBlank() }
            .map(::JSONObject)
}
