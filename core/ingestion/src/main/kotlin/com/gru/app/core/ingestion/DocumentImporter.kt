package com.gru.app.core.ingestion

import com.gru.app.core.common.AppResult
import com.gru.app.core.common.Clock
import com.gru.app.core.common.ContentFreeLogger
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.model.AppError
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentState
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import com.gru.app.core.storage.WriteCheck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import java.io.InputStream

private const val MAX_BYTES = 100L * 1024 * 1024
private const val ORIGINAL = "original.pdf"
private val MAGIC = "%PDF-".toByteArray()

/** The stored copy of an imported PDF, as it was. */
fun FileStore.originalPdf(id: String): File = resolve(StorageArea.DOCUMENTS, "$id/$ORIGINAL")

private class TooLarge : RuntimeException()

/** What the library screen shows besides the list. [working] is the document being read. */
data class ImportStatus(
    val copying: Boolean = false,
    val working: String? = null,
    val page: Int = 0,
    val total: Int = 0,
    val error: AppError? = null,
    val duplicate: Boolean = false,
)

/** Small services, grouped to keep the constructor readable. */
class ImportServices(
    val dispatchers: DispatcherProvider,
    val clock: Clock,
    val ids: IdGenerator,
    val logger: ContentFreeLogger,
)

/**
 * The minimal import of plan Part 2.11: check, copy unchanged, hash, read page text. Actions run one at a time in
 * [scope], which outlives the screen. The full resumable pipeline is Part 3.1.
 */
class DocumentImporter(
    private val store: DocumentStore,
    private val files: FileStore,
    private val extractor: PdfTextExtractor,
    private val scope: CoroutineScope,
    private val services: ImportServices,
) {
    private val lock = Mutex()
    private val list = MutableStateFlow(emptyList<Document>())
    private val state = MutableStateFlow(ImportStatus())

    val documents: StateFlow<List<Document>> = list.asStateFlow()
    val status: StateFlow<ImportStatus> = state.asStateFlow()

    /**
     * Also turns an import that a killed process left behind into a failure that can be retried, and chunks
     * documents imported before search existed.
     */
    fun refresh(): Job =
        action {
            store.documents().filter { it.state == DocumentState.IMPORTING }.forEach {
                store.update(it.copy(state = DocumentState.FAILED, error = AppError.Cancelled))
            }
            store
                .documents()
                .filter { it.state == DocumentState.READY && it.textPages > 0 && store.chunkCount(it.id) == 0 }
                .forEach { index(it.id) }
        }

    fun import(
        title: String,
        open: () -> InputStream?,
    ): Job =
        action {
            state.value = ImportStatus(copying = true)
            val id = services.ids.newId()
            when (val copied = copy(id, open)) {
                is AppResult.Err -> {
                    files.delete(StorageArea.DOCUMENTS, id)
                    state.value = ImportStatus(error = copied.error)
                    services.logger.event("import_rejected", error = copied.error)
                }

                is AppResult.Ok -> {
                    add(Document(id, title, copied.value.first, copied.value.second, services.clock.nowMillis()))
                }
            }
        }

    fun retry(id: String): Job =
        action {
            val document = store.documents().firstOrNull { it.id == id } ?: return@action
            read(document.copy(state = DocumentState.IMPORTING, error = null, textPages = 0))
        }

    /** Removes the stored file, the pages and the record. */
    fun remove(id: String): Job =
        action {
            store.delete(id)
            files.delete(StorageArea.DOCUMENTS, id)
            state.value = ImportStatus()
        }

    private suspend fun add(document: Document) {
        val same = store.documents().firstOrNull { it.sha256 == document.sha256 }
        if (same == null) {
            store.insert(document)
            read(document)
        } else {
            files.delete(StorageArea.DOCUMENTS, document.id)
            // Importing a file that failed before is a retry of it.
            if (same.state == DocumentState.FAILED) {
                read(same.copy(state = DocumentState.IMPORTING, error = null, textPages = 0))
            } else {
                state.value = ImportStatus(duplicate = true)
            }
        }
    }

    /** Gives the checksum and size of the stored copy. */
    private fun copy(
        id: String,
        open: () -> InputStream?,
    ): AppResult<Pair<String, Long>> =
        try {
            val source = open()?.buffered()
            if (source == null) {
                AppResult.Err(AppError.FileUnreadable)
            } else {
                source.use { copy(id, it) }
            }
        } catch (ignored: TooLarge) {
            AppResult.Err(AppError.FileTooLarge)
        } catch (ignored: IOException) {
            AppResult.Err(AppError.FileUnreadable)
        } catch (ignored: SecurityException) {
            AppResult.Err(AppError.FileUnreadable)
        }

    private fun copy(
        id: String,
        source: InputStream,
    ): AppResult<Pair<String, Long>> {
        source.mark(MAGIC.size)
        val head = ByteArray(MAGIC.size)
        var got = 0
        while (got < head.size) {
            val read = source.read(head, got, head.size - got)
            if (read < 0) break
            got += read
        }
        if (!head.contentEquals(MAGIC)) return AppResult.Err(AppError.UnsupportedFormat)
        source.reset()
        val limit = WriteCheck(onProgress = { if (it > MAX_BYTES) throw TooLarge() })
        return when (val written = files.write(StorageArea.DOCUMENTS, "$id/$ORIGINAL", source, check = limit)) {
            is AppResult.Err -> written
            is AppResult.Ok -> AppResult.Ok(written.value.sha256 to written.value.bytes)
        }
    }

    private suspend fun read(document: Document) {
        store.update(document)
        store.clearPages(document.id)
        publish()
        var pages = 0
        var withText = 0
        state.value = ImportStatus(working = document.id)
        val file = files.originalPdf(document.id)
        val error =
            extractor.extract(file) { number, total, text ->
                store.addPage(DocumentPage(document.id, number, text))
                pages = total
                if (text.isNotBlank()) withText++
                state.value = ImportStatus(working = document.id, page = number, total = total)
            }
        // Half a document would answer questions as if it were whole, so a failure keeps no pages.
        if (error == null) index(document.id) else store.clearPages(document.id)
        store.update(
            document.copy(
                state = if (error == null) DocumentState.READY else DocumentState.FAILED,
                pageCount = pages,
                textPages = if (error == null) withText else 0,
                error = error,
            ),
        )
        state.value = ImportStatus()
        services.logger.event("import_done", id = document.id, numbers = mapOf("pages" to pages.toLong()), error = error)
    }

    private suspend fun index(id: String) = store.replaceChunks(id, Chunker.chunk(store.pages(id)))

    private suspend fun publish() {
        list.value = store.documents()
    }

    private fun action(block: suspend () -> Unit): Job =
        scope.launch(services.dispatchers.io) {
            lock.withLock {
                block()
                publish()
            }
        }
}
