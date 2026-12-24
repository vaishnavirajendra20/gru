package com.gru.app.core.ingestion

import com.gru.app.core.common.AppResult
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.ImportStore
import com.gru.app.core.model.AppError
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.DocumentType
import com.gru.app.core.model.DocumentVersion
import com.gru.app.core.model.ImportJob
import com.gru.app.core.model.ImportStage
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import com.gru.app.core.storage.WriteCheck
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.MessageDigest

private const val MAX_IMAGES = 100

internal class TooLarge : RuntimeException()

/** Ends a run that has nothing more to do, with what to tell the student. */
internal class Stop(
    val notice: ImportNotice,
) : RuntimeException()

/** What each [ImportStage] does. Every step can be run again after being cut off. */
internal class ImportSteps(
    private val store: DocumentStore,
    private val jobs: ImportStore,
    private val files: FileStore,
    private val sources: ImportSources,
    private val parsers: List<DocumentParser>,
    private val derived: DerivedPdf,
    private val reader: PageReader,
    private val structures: Structures,
    private val chunking: Chunking,
    private val services: ImportServices,
    private val reanchor: suspend (Document) -> Unit,
    private val hooks: () -> PipelineHooks,
) {
    suspend fun run(job: ImportJob): ImportJob =
        when (job.stage) {
            ImportStage.VALIDATE -> {
                validate(job)
            }

            ImportStage.COPY -> {
                copy(job)
            }

            ImportStage.HASH -> {
                hash(job)
            }

            ImportStage.PARSE -> {
                parse(job)
            }

            ImportStage.STRUCTURE -> {
                job.also {
                    derive(it)
                    structures.build(it.documentId, it.version, it.type)
                }
            }

            ImportStage.CHUNK -> {
                job.also { chunking.chunk(it.documentId, it.version, it.type, PARSER_VERSION) }
            }

            ImportStage.EMBED -> {
                job.also { hooks().embed() }
            }

            ImportStage.VERIFY -> {
                job.also { verify(it) }
            }

            // Whether a page needs recognising is decided page by page while parsing. The word index follows the
            // chunk table by itself.
            ImportStage.DETECT, ImportStage.INDEX, ImportStage.COMPLETE -> {
                job
            }
        }

    private fun validate(job: ImportJob): ImportJob {
        if (job.sources.isEmpty() || job.sources.size > MAX_IMAGES) throw Unreadable(AppError.FileTooLarge)
        val head = ByteArray(TypeDetector.HEAD_BYTES)
        val read = open(job.sources.first()).use { it.fill(head) }
        return when (val type = TypeDetector.detect(head.copyOf(read), job.name)) {
            is AppResult.Err -> {
                throw Unreadable(type.error)
            }

            is AppResult.Ok -> {
                if (job.sources.size > 1 && type.value != DocumentType.IMAGE) throw Unreadable(AppError.UnsupportedFormat)
                job.copy(type = type.value)
            }
        }
    }

    private suspend fun copy(job: ImportJob): ImportJob {
        DocumentFiles.delete(files, job.documentId, job.version)
        val hashes = mutableListOf<String>()
        var size = 0L
        val max = TypeDetector.maxBytes(job.type)
        job.sources.forEachIndexed { i, source ->
            currentCoroutineContext().ensureActive()
            val path = DocumentFiles.original(job.documentId, job.version, job.type, i + 1)
            val limit = WriteCheck(onProgress = { if (it > max) throw TooLarge() })
            when (val written = open(source).use { files.write(StorageArea.DOCUMENTS, path, it, check = limit) }) {
                is AppResult.Err -> {
                    throw Unreadable(written.error)
                }

                is AppResult.Ok -> {
                    hashes += written.value.sha256
                    size += written.value.bytes
                }
            }
        }
        return job.copy(sha256 = combine(hashes), sizeBytes = size)
    }

    private suspend fun hash(job: ImportJob): ImportJob {
        val all = store.documents()
        val own = all.first { it.id == job.documentId }
        if (job.version > 1 && own.sha256 == job.sha256) throw Stop(ImportNotice.Unchanged)
        val same = all.firstOrNull { it.id != job.documentId && it.sha256 == job.sha256 }
        if (same != null) {
            // An earlier attempt at this file that failed gives way to this one.
            if (same.state != DocumentState.FAILED) throw Stop(ImportNotice.Duplicate)
            store.delete(same.id)
            files.delete(StorageArea.DOCUMENTS, same.id)
        }
        if (job.version == 1) store.update(own.copy(sha256 = job.sha256, sizeBytes = job.sizeBytes, type = job.type))
        return job
    }

    private suspend fun parse(job: ImportJob): ImportJob {
        val parser = parsers.first { job.type in it.types }
        val originals = DocumentFiles.originals(files, job.documentId, job.version, job.type)
        if (originals.isEmpty()) throw Unreadable(AppError.FileUnreadable)
        var current = job
        val error =
            try {
                parser.parse(originals, job.page + 1) { number, total, parsed ->
                    currentCoroutineContext().ensureActive()
                    val read = reader.read(job.documentId, job.type, originals, number, parsed)
                    store.addPage(read.page, job.version, read.blocks)
                    current = save(current.copy(page = number, total = total, attempt = 1))
                    hooks().changed()
                }
            } finally {
                reader.release()
            }
        if (error != null) throw Unreadable(error)
        return current
    }

    /** Everything that is not a PDF gets one, page for page, so that the reader and citations work the same. */
    private suspend fun derive(job: ImportJob) {
        if (job.type == DocumentType.PDF) return
        val pages = store.pages(job.documentId, job.version).map { it.text }
        val out = ByteArrayOutputStream()
        derived.write(job.type, DocumentFiles.originals(files, job.documentId, job.version, job.type), pages, out)
        val path = DocumentFiles.derived(job.documentId, job.version)
        val written = files.write(StorageArea.DOCUMENTS, path, out.toByteArray().inputStream())
        if (written is AppResult.Err) throw Unreadable(written.error)
    }

    /** The stored original is still what was copied, and no page is missing. */
    private suspend fun verify(job: ImportJob) {
        val hashes = DocumentFiles.originals(files, job.documentId, job.version, job.type).map { files.sha256(it) }
        if (combine(hashes) != job.sha256) throw Unreadable(AppError.FileUnreadable)
        if (store.pages(job.documentId, job.version).size != job.total) throw Unreadable(AppError.ParseFailed)
        if (!hooks().validate()) throw Unreadable(AppError.ParseFailed)
    }

    suspend fun complete(job: ImportJob) {
        val document = store.documents().first { it.id == job.documentId }
        val pages = store.pages(job.documentId, job.version)
        jobs.addVersion(
            DocumentVersion(
                job.documentId,
                job.version,
                job.sha256,
                job.sizeBytes,
                PARSER_VERSION,
                CHUNKER_VERSION,
                pages.size,
                services.clock.nowMillis(),
            ),
        )
        val ready = ready(document, job, pages)
        store.update(ready)
        if (job.version > 1) moveAnnotations(ready)
        for (old in 1 until job.version) {
            store.clearPages(job.documentId, old)
            DocumentFiles.delete(files, job.documentId, old)
        }
        jobs.deleteJob(job.documentId)
        services.logger.event("import_done", id = job.documentId, numbers = mapOf("pages" to pages.size.toLong()))
    }

    /**
     * The student's highlights follow their words. The new version is in place by now, so neither a failure here nor a
     * cancel may undo it: an annotation left behind is shown as not found.
     */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun moveAnnotations(document: Document) =
        withContext(NonCancellable) {
            try {
                reanchor(document)
            } catch (ignored: Exception) {
                services.logger.event("reanchor_failed", id = document.id, error = AppError.Unknown)
            }
        }

    private suspend fun save(job: ImportJob): ImportJob = job.also { jobs.saveJob(it) }

    private fun open(source: String) = sources.open(source) ?: throw Unreadable(AppError.FileUnreadable)
}

private fun ready(
    document: Document,
    job: ImportJob,
    pages: List<DocumentPage>,
) = document.copy(
    sha256 = job.sha256,
    sizeBytes = job.sizeBytes,
    type = job.type,
    version = job.version,
    state = DocumentState.READY,
    pageCount = pages.size,
    textPages = pages.count { it.text.isNotBlank() },
    doubtfulPages = pages.count { it.doubtful },
    error = null,
)

private fun combine(hashes: List<String>): String =
    hashes.singleOrNull()
        ?: MessageDigest.getInstance("SHA-256").digest(hashes.joinToString("").toByteArray()).joinToString("") {
            "%02x".format(it)
        }

private fun InputStream.fill(into: ByteArray): Int {
    var got = 0
    while (got < into.size) {
        val read = read(into, got, into.size - got)
        if (read < 0) break
        got += read
    }
    return got
}
