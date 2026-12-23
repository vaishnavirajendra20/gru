package com.gru.app.benchmark

import android.provider.Settings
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
import com.gru.app.core.ingestion.ImportPipeline
import com.gru.app.core.ingestion.ImportServices
import com.gru.app.core.ingestion.ImportSources
import com.gru.app.core.ingestion.PageReader
import com.gru.app.core.ingestion.PdfBoxOutliner
import com.gru.app.core.ingestion.PdfBoxTextExtractor
import com.gru.app.core.ingestion.PdfParser
import com.gru.app.core.ingestion.Structures
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.ImportJob
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.ModelPurpose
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
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

private const val ID = "gate-book"

/** The page of the book that answers each question; 0 for what the book does not hold. */
private val QUESTIONS =
    listOf(
        "What is the general form of a quadratic equation?" to 4,
        "What is a radian?" to 16,
        "What does Newton's first law say?" to 21,
        "What is momentum?" to 26,
        "What is electric current?" to 31,
        "How does a covalent bond form?" to 41,
        "How many particles are in one mole?" to 46,
        "What is formed in a neutralisation reaction?" to 49,
        "Who painted the Mona Lisa?" to 0,
        "What is the capital city of Australia?" to 0,
    )

/** Stage 3 gate: a book is imported and asked about with the device in airplane mode. Prints one line per question. */
class Stage3GateTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val book = File("/data/local/tmp/gru-book.pdf")
    private val embedding = File("/data/local/tmp/gru-embed.onnx")
    private val language = File("/data/local/tmp/gru-model.litertlm")

    @Test
    fun importAndAskOffline(): Unit =
        runBlocking {
            assumeTrue("book and models not pushed", listOf(book, embedding, language).all { it.canRead() })
            assertEquals(1, Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0))
            val assets = ModelCatalogue.models.map { it.asset }
            val embedder = OnnxEmbeddingProvider(context, assets.first { it.purpose == ModelPurpose.SEARCH }) { embedding }
            val documents = DocumentStore.open(context)
            import(documents, embedder)

            val vectors = VectorStore.open(context)
            EmbeddingIndexer(vectors, embedder, CoroutineScope(Dispatchers.Default)).update().join()
            val keyword = KeywordRetriever(documents)
            val hybrid = HybridRetriever(keyword, embedder, FlatVectorIndex(vectors, { embedder.vectorKey }), vectors)
            val provider = LiteRtLanguageModelProvider(context.cacheDir, AndroidDispatchers())
            val asset = assets.first { it.purpose == ModelPurpose.LANGUAGE }
            check(provider.load(asset, language, LoadConfig(contextLength = 2048)) is AppResult.Ok)
            val chunks = ChunkContext.open(context)
            val metrics = ReliabilityMetrics()
            val answerer =
                GroundedAnswerer(
                    RoutedRetriever(hybrid, keyword, chunks, documents)::retrieve,
                    StructuredGenerator(PromptRunner(provider), metrics),
                    { provider.capabilities()?.modelId },
                    metrics,
                    ContextAssembler({ id, at -> chunks.neighbours(id, at) }, { 2048 }) {
                        (provider.countTokens(it) as AppResult.Ok).value
                    },
                )
            for ((question, page) in QUESTIONS) {
                val result = answerer.answer(question)
                val answered = result as? GroundedResult.Answered
                val pages =
                    answered
                        ?.citations
                        ?.map { it.hit.chunk.page }
                        .orEmpty()
                val said = answered?.text?.replace('\n', ' ') ?: result.javaClass.simpleName
                println("GATE want=$page cited=$pages | $question | $said")
            }
            provider.unload()
            embedder.release()
            documents.delete(ID)
            File(context.filesDir, "gate").deleteRecursively()
        }

    private suspend fun import(
        documents: DocumentStore,
        embedder: OnnxEmbeddingProvider,
    ) {
        documents.documents().forEach { documents.delete(it.id) }
        val files = FileStore(File(context.filesDir, "gate")).apply { ensureLayout() }
        val jobs = ImportStore.open(context)
        val source =
            object : ImportSources {
                override fun open(source: String) = book.inputStream()
            }
        val none = File("/data/local/tmp/none")
        val pipeline =
            ImportPipeline(
                documents,
                jobs,
                files,
                source,
                listOf(PdfParser(PdfBoxTextExtractor(context))),
                AndroidDerivedPdf(),
                PageReader(AndroidPageImages(files), PaddleOcrProvider(context, detectorFile = { none }, readerFile = { none })),
                Structures(documents, files, PdfBoxOutliner(context)),
                Chunker(count = embedder::countTokens),
                ImportServices(AndroidDispatchers(), SystemClock, UuidGenerator, ContentFreeLogger {}),
            )
        documents.insert(Document(ID, "Science book", "pending:$ID", 0, SystemClock.nowMillis()))
        jobs.saveJob(ImportJob(ID, 1, "book.pdf", listOf("book")))
        pipeline.run(ID)
        val book = documents.documents().single()
        assertEquals(DocumentState.READY, book.state)
        println("GATE imported pages=${book.pageCount}")
    }
}
