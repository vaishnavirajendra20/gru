package com.gru.app.core.ingestion

import com.gru.app.core.common.AppResult
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.ImportStore
import com.gru.app.core.model.AppError
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.ImportJob
import com.gru.app.core.model.ImportStage
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.xml.sax.SAXException
import java.io.IOException
import java.util.zip.ZipException

/** Bumped when a parser starts to read a file differently. */
const val PARSER_VERSION = "3"

/** A step that kills the process every time must not be retried for ever. */
private const val MAX_ATTEMPTS = 3

/** Something the library screen should say once. */
sealed interface ImportNotice {
    data object Duplicate : ImportNotice

    /** The file chosen as a newer version is the same as the current one. */
    data object Unchanged : ImportNotice

    data class Failed(
        val error: AppError,
    ) : ImportNotice
}

/** What the pipeline needs from outside this module. */
class PipelineHooks(
    /** Gives vectors to the new chunks, if a search model is installed. */
    val embed: suspend () -> Unit = {},
    /** Called when the stored documents or jobs changed. */
    val changed: suspend () -> Unit = {},
    val notice: (ImportNotice) -> Unit = {},
    /** Called before each step; tests use it to stop the process there. */
    val entering: (ImportStage) -> Unit = {},
    /** Whether the search index is sound; a document is not called ready until it is (plan T3.6.4). */
    val validate: suspend () -> Boolean = { true },
)

/**
 * Runs one [ImportJob] from the step it had reached (plan T3.1.1). Every step can be run again after being cut off,
 * and the job is saved after each one. Jobs run one at a time.
 */
class ImportPipeline(
    private val store: DocumentStore,
    private val jobs: ImportStore,
    private val files: FileStore,
    private val sources: ImportSources,
    parsers: List<DocumentParser>,
    derived: DerivedPdf,
    reader: PageReader,
    structures: Structures,
    chunker: Chunker,
    private val services: ImportServices,
    /** Run when a new version of a document has taken over, to move what the student marked on it. */
    reanchor: suspend (Document) -> Unit = {},
) {
    private val lock = Mutex()
    var hooks = PipelineHooks()
    private val chunking = Chunking(store, jobs, structures, chunker)
    private val steps =
        ImportSteps(store, jobs, files, sources, parsers, derived, reader, structures, chunking, services, reanchor) { hooks }

    suspend fun run(documentId: String) =
        withContext(services.dispatchers.io) {
            lock.withLock {
                val job = find(documentId)
                if (job == null || job.error != null) return@withLock
                if (job.attempt >= MAX_ATTEMPTS) fail(job, AppError.Unknown) else advance(save(job.copy(attempt = job.attempt + 1)))
                hooks.changed()
            }
        }

    @Suppress("TooGenericExceptionCaught") // every failure has to end up in the job, sorted by [errorOf]
    private suspend fun advance(start: ImportJob) {
        var job = start
        try {
            while (job.stage != ImportStage.COMPLETE) {
                currentCoroutineContext().ensureActive()
                hooks.entering(job.stage)
                val done = steps.run(job)
                // Progress was made, so earlier attempts were not a crash loop.
                job = save(done.copy(stage = ImportStage.entries[done.stage.ordinal + 1], attempt = 1))
                // The copies are checked and safe now.
                if (job.stage == ImportStage.DETECT) job.sources.forEach(sources::release)
            }
            hooks.entering(job.stage)
            steps.complete(job)
        } catch (stop: Stop) {
            drop(job)
            hooks.notice(stop.notice)
        } catch (cancelled: CancellationException) {
            // The system will run it again; a cancel by the student is finished by [cancel].
            withContext(NonCancellable) { find(job.documentId)?.let { save(it.copy(attempt = 0)) } }
            throw cancelled
        } catch (failure: Exception) {
            fail(job, errorOf(failure))
        } catch (ignored: OutOfMemoryError) {
            fail(job, AppError.OutOfMemory)
        }
    }

    /** Puts back the chunks of the version a replacement was going to take over from. */
    private suspend fun restore(job: ImportJob) {
        val document = store.documents().firstOrNull { it.id == job.documentId } ?: return
        chunking.chunk(document.id, job.version - 1, document.type, PARSER_VERSION)
    }

    suspend fun upToDate(document: Document) = chunking.upToDate(document)

    /** After the running work was cancelled: a new file waits for "try again", a replacement is thrown away. */
    suspend fun cancel(documentId: String) =
        lock.withLock {
            val job = find(documentId) ?: return@withLock
            if (job.version > 1) drop(job) else fail(job, AppError.Cancelled)
        }

    /**
     * A job that reads the stored originals once more, as a new version, so that the current one stays if it fails.
     * Used for scans imported before the reading models were.
     */
    suspend fun rereading(documentId: String): ImportJob? =
        lock.withLock {
            val document = store.documents().firstOrNull { it.id == documentId && it.state == DocumentState.READY }
            if (document == null || find(documentId) != null) return@withLock null
            val version = document.version + 1
            DocumentFiles.originals(files, documentId, document.version, document.type).forEachIndexed { i, original ->
                val path = DocumentFiles.original(documentId, version, document.type, i + 1)
                val copied = original.inputStream().use { files.write(StorageArea.DOCUMENTS, path, it) }
                if (copied is AppResult.Err) return@withLock null
            }
            ImportJob(
                documentId,
                version,
                document.title,
                emptyList(),
                ImportStage.PARSE,
                document.type,
                sha256 = document.sha256,
                sizeBytes = document.sizeBytes,
            )
        }

    /** Removes the document, its files and its job. */
    suspend fun remove(documentId: String) =
        lock.withLock {
            find(documentId)?.sources?.forEach(sources::release)
            store.delete(documentId)
            files.delete(StorageArea.DOCUMENTS, documentId)
        }

    /** Keeps the job, so the student can try again; half a new version never answers questions. */
    private suspend fun fail(
        job: ImportJob,
        error: AppError,
    ) {
        store.clearPages(job.documentId, job.version)
        restore(job)
        // Once the file is copied, trying again works from the copy; the chosen source may be out of reach by then.
        val again = if (job.stage > ImportStage.HASH) ImportStage.PARSE else ImportStage.VALIDATE
        save(job.copy(stage = again, page = 0, total = 0, attempt = 0, error = error))
        val document = store.documents().firstOrNull { it.id == job.documentId }
        if (document != null && job.version == 1) {
            store.update(document.copy(state = DocumentState.FAILED, error = error, pageCount = 0, textPages = 0))
        }
        services.logger.event("import_failed", id = job.documentId, error = error)
        hooks.changed()
    }

    /** Throws the job away: a new file disappears, a replaced one stays as it was. */
    private suspend fun drop(job: ImportJob) {
        job.sources.forEach(sources::release)
        if (job.version > 1) {
            restore(job)
            store.clearPages(job.documentId, job.version)
            DocumentFiles.delete(files, job.documentId, job.version)
            jobs.deleteJob(job.documentId)
        } else {
            store.delete(job.documentId)
            files.delete(StorageArea.DOCUMENTS, job.documentId)
        }
        hooks.changed()
    }

    private suspend fun find(documentId: String) = jobs.jobs().firstOrNull { it.documentId == documentId }

    private suspend fun save(job: ImportJob): ImportJob = job.also { jobs.saveJob(it) }
}

/** What the student is told about a failure. Anything unforeseen means the file could not be read. */
private fun errorOf(failure: Exception): AppError =
    when (failure) {
        is Unreadable -> failure.error
        is TooLarge -> AppError.FileTooLarge
        is ZipException, is SAXException -> AppError.ParseFailed
        is IOException, is SecurityException -> AppError.FileUnreadable
        else -> AppError.Unknown
    }
