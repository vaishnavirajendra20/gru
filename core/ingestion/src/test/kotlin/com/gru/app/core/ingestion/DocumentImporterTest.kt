package com.gru.app.core.ingestion

import com.gru.app.core.common.ContentFreeLogger
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.model.AppError
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.SearchHit
import com.gru.app.core.storage.FileStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DocumentImporterTest {
    @get:Rule val folder = TemporaryFolder()

    private val store = MemoryStore()
    private var failure: AppError? = null
    private var ids = 0

    private val extractor =
        PdfTextExtractor { _, onPage ->
            onPage(1, 2, "first page")
            failure ?: run {
                onPage(2, 2, "")
                null
            }
        }

    private val inline =
        object : DispatcherProvider {
            override val main = Dispatchers.Unconfined
            override val default = Dispatchers.Unconfined
            override val io = Dispatchers.Unconfined
        }

    private fun importer(): DocumentImporter {
        val files = FileStore(folder.root, reserveBytes = 10).also { it.ensureLayout() }
        val services = ImportServices(inline, { 1L }, { "d${++ids}" }, ContentFreeLogger {})
        return DocumentImporter(store, files, extractor, CoroutineScope(Dispatchers.Unconfined), services)
    }

    private fun DocumentImporter.put(text: String) = runBlocking { import("Notes") { text.byteInputStream() }.join() }

    private val stored get() = File(folder.root, "documents").list().orEmpty().toList()

    @Test
    fun keepsTheOriginalAndItsPages() {
        val importer = importer()
        importer.put("%PDF-1.7 body")
        val document = importer.documents.value.single()
        assertEquals(DocumentState.READY, document.state)
        assertEquals(2 to 1, document.pageCount to document.textPages)
        assertEquals("%PDF-1.7 body", File(folder.root, "documents/d1/original.pdf").readText())
        assertEquals(listOf("first page", ""), runBlocking { store.pages("d1").map { it.text } })
        assertEquals(listOf(1), store.chunks.getValue("d1").map { it.page })
    }

    @Test
    fun theSameFileIsNotImportedTwice() {
        val importer = importer()
        importer.put("%PDF-1.7 body")
        importer.put("%PDF-1.7 body")
        assertEquals(true, importer.status.value.duplicate)
        assertEquals(1, importer.documents.value.size)
        assertEquals(listOf("d1"), stored)
    }

    @Test
    fun anythingThatIsNotAPdfIsRefusedAndLeavesNothing() {
        val importer = importer()
        importer.put("PK zip file")
        assertEquals(AppError.UnsupportedFormat, importer.status.value.error)
        assertEquals(emptyList<Document>(), importer.documents.value)
        assertEquals(emptyList<String>(), stored)
    }

    @Test
    fun aDamagedFileKeepsNoPagesAndCanBeRetried() =
        runBlocking {
            val importer = importer()
            failure = AppError.ParseFailed
            importer.put("%PDF-broken")
            assertEquals(
                DocumentState.FAILED,
                importer.documents.value
                    .single()
                    .state,
            )
            assertEquals(
                AppError.ParseFailed,
                importer.documents.value
                    .single()
                    .error,
            )
            assertEquals(0, store.pages("d1").size)

            failure = null
            importer.retry("d1").join()
            assertEquals(
                DocumentState.READY,
                importer.documents.value
                    .single()
                    .state,
            )
            assertEquals(2, store.pages("d1").size)
        }

    @Test
    fun anImportLeftByAKilledProcessCanBeRetried() =
        runBlocking {
            store.insert(Document("old", "Old", "hash", 1, 1))
            val importer = importer()
            importer.refresh().join()
            assertEquals(
                DocumentState.FAILED,
                importer.documents.value
                    .single()
                    .state,
            )
        }

    @Test
    fun removingDeletesFileRecordAndPages() =
        runBlocking {
            val importer = importer()
            importer.put("%PDF-1.7 body")
            importer.remove("d1").join()
            assertEquals(emptyList<Document>(), importer.documents.value)
            assertEquals(0, store.pages("d1").size)
            assertEquals(emptyList<String>(), stored)
        }

    private class MemoryStore : DocumentStore {
        val chunks = mutableMapOf<String, List<DocumentChunk>>()

        private val documents = mutableMapOf<String, Document>()
        private val pages = mutableListOf<DocumentPage>()

        override suspend fun insert(document: Document) {
            documents[document.id] = document
        }

        override suspend fun update(document: Document) = insert(document)

        override suspend fun documents() = documents.values.toList()

        override suspend fun addPage(page: DocumentPage) {
            pages += page
        }

        override suspend fun pages(documentId: String) = pages.filter { it.documentId == documentId }

        override suspend fun clearPages(documentId: String) {
            pages.removeAll { it.documentId == documentId }
        }

        override suspend fun replaceChunks(
            documentId: String,
            chunks: List<DocumentChunk>,
        ) {
            this.chunks[documentId] = chunks
        }

        override suspend fun chunkCount(documentId: String) = chunks[documentId]?.size ?: 0

        override suspend fun search(
            match: String,
            documentId: String?,
            limit: Int,
        ) = emptyList<SearchHit>()

        override suspend fun delete(documentId: String) {
            chunks.remove(documentId)
            documents.remove(documentId)
            clearPages(documentId)
        }
    }
}
