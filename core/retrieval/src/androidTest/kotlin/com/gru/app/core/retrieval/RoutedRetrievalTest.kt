package com.gru.app.core.retrieval

import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.aiapi.EmbedKind
import com.gru.app.core.aiapi.EmbeddingProvider
import com.gru.app.core.common.AppResult
import com.gru.app.core.database.ChunkContext
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.VectorStore
import com.gru.app.core.model.AppError
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.RetrievalScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

private const val ID = "route-test"
private const val OTHER = "route-test-other"

/** The routes that read the document's own structure, on the device database (no search model). */
class RoutedRetrievalTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val documents = DocumentStore.open(context)
    private val none =
        object : EmbeddingProvider {
            override val modelId = "none"
            override val modelVersion = "0"
            override val dimensions = 1
            override val maxTokens = 1

            override fun countTokens(text: String) = 0

            override suspend fun embed(
                texts: List<String>,
                kind: EmbedKind,
            ): AppResult<List<FloatArray>> = AppResult.Err(AppError.ModelMissing)
        }
    private val keyword = KeywordRetriever(documents)
    private val vectors = VectorStore.open(context)
    private val retriever =
        RoutedRetriever(
            HybridRetriever(keyword, none, FlatVectorIndex(vectors, { "none" }), vectors),
            keyword,
            ChunkContext.open(context),
            documents,
        )

    @Before
    fun add() =
        runBlocking {
            documents.delete(ID)
            documents.insert(Document(ID, "Notes", ID, 1, 1, DocumentState.READY, pageCount = 3, textPages = 3))
            // Three pages, four chunks each, a section per page.
            val chunks =
                (0 until 12).map {
                    DocumentChunk(ID, it / 4 + 1, it, null, "line $it about cells", sectionPath = "Part ${it / 4 + 1}")
                }
            documents.replaceChunks(ID, chunks)
        }

    @After
    fun remove() = runBlocking { documents.delete(ID) }

    private fun ask(question: String) = runBlocking { retriever.retrieve(question, RetrievalScope.of(ID)) }

    @Test
    fun aPageQuestionReadsThatPageInOrder() {
        val found = ask("What is on page 2?")
        assertEquals(Route.PAGE, found.route)
        assertEquals(listOf(4, 5, 6, 7), found.hits.map { it.chunk.position })
        assertEquals(0, ask("What is on page 9?").hits.size)
    }

    @Test
    fun aQuestionAboutTheWholeDocumentReadsAcrossIt() {
        val found = ask("Summarise this document")
        assertEquals(Route.OVERVIEW, found.route)
        assertEquals(setOf(1, 2, 3), found.hits.map { it.chunk.page }.toSet())
        assertEquals(8, found.hits.size)
    }

    @Test
    fun onlyTheChosenFilesAreSearched() =
        runBlocking {
            documents.delete(OTHER)
            documents.insert(Document(OTHER, "Left out", OTHER, 1, 1, DocumentState.READY, pageCount = 1, textPages = 1))
            documents.replaceChunks(OTHER, listOf(DocumentChunk(OTHER, 1, 0, null, "other cells")))

            suspend fun found(chosen: Set<String>) =
                retriever
                    .retrieve("cells", RetrievalScope(chosen))
                    .hits
                    .map { it.chunk.documentId }
                    .toSet()
            assertEquals(setOf(ID), found(setOf(ID)))
            assertEquals(setOf(ID, OTHER), found(setOf(ID, OTHER)))
            assertEquals(emptySet<String>(), found(emptySet()))
            documents.delete(OTHER)
        }

    @Test
    fun countsAreCounted() {
        val found = ask("How many pages does this file have?")
        assertEquals(Counting.PAGES to 3, found.counting to found.count)
    }
}
