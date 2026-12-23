package com.gru.app.benchmark

import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.ai.embedding.OnnxEmbeddingProvider
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.VectorStore
import com.gru.app.core.ingestion.CHUNKING
import com.gru.app.core.ingestion.Chunker
import com.gru.app.core.ingestion.ChunkingConfig
import com.gru.app.core.ingestion.Structures
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.DocumentType
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.model.SearchHit
import com.gru.app.core.retrieval.EmbeddingIndexer
import com.gru.app.core.retrieval.FlatVectorIndex
import com.gru.app.core.retrieval.HybridRetriever
import com.gru.app.core.retrieval.KeywordRetriever
import com.gru.app.core.retrieval.vectorKey
import com.gru.app.core.storage.FileStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

private const val PREFIX = "sweep-"
private const val TAG = "CHUNKING"
private const val PASSAGES_PER_PAGE = 5

/** Tokens of retrieved text a comparison is held to, so that bigger chunks do not win by returning more. */
private const val BUDGET = 256
private val SIZES = listOf(48, 64, 96, 128, 192, 256)

/**
 * T3.4.6: chunk size and overlap against the seed retrieval questions, each seed document being one file of several
 * pages. A chunk counts when it holds a sentence of an expected passage. Needs the search model at
 * /data/local/tmp/gru-embed.onnx and is skipped without it.
 */
class ChunkingSweepTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test
    fun sweepOnTheSeedSet() =
        runBlocking {
            val file = File("/data/local/tmp/gru-embed.onnx")
            assumeTrue("search model not pushed", file.canRead())
            val asset = ModelCatalogue.models.first { it.asset.purpose == ModelPurpose.SEARCH }.asset
            val provider = OnnxEmbeddingProvider(context, asset) { file }
            val documents = DocumentStore.open(context)
            val vectors = VectorStore.open(context)
            val structures = Structures(documents, FileStore(File(context.cacheDir, "sweep")).also { it.ensureLayout() }) { error("") }
            val passages = asset("seed-docs/v1/passages.jsonl")
            val sentences = passages.associate { it.getString("id") to it.getString("text").split(Regex("(?<=[.!?]) ")) }
            val questions = asset("seed-retrieval/v1/questions.jsonl").filterNot { it.getBoolean("mustAbstain") }

            val configs = SIZES.flatMap { size -> listOf(0, 1).map { ChunkingConfig(size, it) } }
            for (config in configs) {
                val chunks = mutableListOf<DocumentChunk>()
                documents.documents().filter { it.id.startsWith(PREFIX) }.forEach { documents.delete(it.id) }
                passages.groupBy { it.getString("docId") }.forEach { (docId, own) ->
                    val id = "$PREFIX$docId-${System.nanoTime()}"
                    documents.insert(Document(id, docId, id, 1, 1, DocumentState.READY, type = DocumentType.TEXT))
                    val pages =
                        own.chunked(PASSAGES_PER_PAGE).mapIndexed { i, page ->
                            val title = if (i == 0) "# ${own.first().getString("title")}\n\n" else ""
                            DocumentPage(id, i + 1, title + page.joinToString("\n\n") { it.getString("text") })
                        }
                    pages.forEach { documents.addPage(it) }
                    val structure = structures.build(id, 1, DocumentType.TEXT)
                    val made = Chunker(config, provider::countTokens).chunk(pages, structure)
                    documents.replaceChunks(id, made)
                    chunks += made
                }
                EmbeddingIndexer(vectors, provider, CoroutineScope(Dispatchers.Default)).update().join()

                val keyword = KeywordRetriever(documents)
                val hybrid = HybridRetriever(keyword, provider, FlatVectorIndex(vectors, { provider.vectorKey }), vectors)
                val systems: Map<String, suspend (String) -> List<SearchHit>> =
                    mapOf("keyword" to { q -> keyword.search(q, limit = 10) }, "hybrid" to { q -> hybrid.search(q, limit = 10) })
                val tokens = chunks.map { provider.countTokens(it.text) }
                val chosen = if (config == CHUNKING) " chosen" else ""
                println(
                    "$TAG size=${config.maxTokens} overlap=${config.overlapSentences} chunks=${chunks.size} " +
                        "meanTokens=${tokens.average().toInt()} maxTokens=${tokens.max()}$chosen",
                )
                for ((name, search) in systems) {
                    var first = 0
                    var third = 0
                    var inBudget = 0
                    var reciprocal = 0.0
                    for (question in questions) {
                        val expected = question.getJSONArray("expectedPassageIds")
                        val wanted = (0 until expected.length()).flatMap { sentences.getValue(expected.getString(it)) }
                        val found = search(question.getString("question"))
                        val rank = found.indexOfFirst { hit -> wanted.any { it in hit.chunk.text } } + 1
                        var spent = 0
                        val fits = found.takeWhile { hit -> (spent + provider.countTokens(hit.chunk.text)).also { spent = it } <= BUDGET }
                        if (rank == 1) first++
                        if (rank in 1..3) third++
                        if (rank in 1..fits.size) inBudget++
                        if (rank > 0) reciprocal += 1.0 / rank
                    }
                    val n = questions.size.toDouble()
                    println(
                        "$TAG   $name r1=%.3f r3=%.3f mrr=%.3f recallIn${BUDGET}Tokens=%.3f"
                            .format(first / n, third / n, reciprocal / n, inBudget / n),
                    )
                }
            }
            documents.documents().filter { it.id.startsWith(PREFIX) }.forEach { documents.delete(it.id) }
            provider.release()
        }

    private fun asset(name: String) =
        instrumentation.context.assets
            .open(name)
            .bufferedReader()
            .readLines()
            .filter { it.isNotBlank() }
            .map(::JSONObject)
}
