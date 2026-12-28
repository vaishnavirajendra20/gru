package com.gru.app.core.ingestion

import com.gru.app.core.common.Clock
import com.gru.app.core.common.ContentFreeLogger
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.ImportStore
import com.gru.app.core.model.AppError
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.ImportJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.InputStream

/** Small services, grouped to keep constructors readable. */
class ImportServices(
    val dispatchers: DispatcherProvider,
    val clock: Clock,
    val ids: IdGenerator,
    val logger: ContentFreeLogger,
)

/** Reaches the files the student chose. */
interface ImportSources {
    fun open(source: String): InputStream?

    /** The source is not needed any more. */
    fun release(source: String) = Unit
}

/** Runs jobs where they survive the screen and the process. */
interface ImportScheduler {
    fun enqueue(documentId: String)

    fun cancel(documentId: String)
}

/** A file, or the pages of one, that the student chose. [name] is the file name with its extension. */
data class ImportRequest(
    val name: String,
    val sources: List<String>,
)

/**
 * What the screens use: the list of documents, the unfinished imports and the actions on them. The work itself is
 * done by [ImportPipeline]. Actions run in [scope], which outlives the screen.
 */
class DocumentImporter(
    private val store: DocumentStore,
    private val imports: ImportStore,
    private val pipeline: ImportPipeline,
    private val scheduler: ImportScheduler,
    private val scope: CoroutineScope,
    private val services: ImportServices,
) {
    private val list = MutableStateFlow(emptyList<Document>())
    private val pending = MutableStateFlow(emptyMap<String, ImportJob>())
    private val said = MutableStateFlow<ImportNotice?>(null)

    val documents: StateFlow<List<Document>> = list.asStateFlow()

    /** Unfinished imports by document id. */
    val jobs: StateFlow<Map<String, ImportJob>> = pending.asStateFlow()

    val notice: StateFlow<ImportNotice?> = said.asStateFlow()

    /** The pipeline reports through this; call once when both are built. */
    fun hooks(
        embed: suspend () -> Unit,
        validate: suspend () -> Boolean = { true },
    ) = PipelineHooks(embed, ::publish, { said.value = it }, validate = validate)

    /** Picks up imports a killed process left behind, and cuts documents chunked in an older way again. */
    fun refresh(): Job =
        action {
            val jobs = imports.jobs().associateBy { it.documentId }
            for (document in store.documents()) {
                if (document.state == DocumentState.IMPORTING && document.id !in jobs) {
                    store.update(document.copy(state = DocumentState.FAILED, error = AppError.Cancelled))
                }
                // One being replaced is chunked by its import.
                if (document.state == DocumentState.READY && document.textPages > 0 && document.id !in jobs) {
                    pipeline.upToDate(document)
                }
            }
            jobs.values.filter { it.error == null }.forEach { scheduler.enqueue(it.documentId) }
        }

    /** The files that unfinished imports still need, read from disk so that it is right straight after a start. */
    val sourcesStillNeeded: suspend () -> List<String> = { imports.jobs().flatMap { it.sources } }

    /** Each request becomes one document. */
    fun import(requests: List<ImportRequest>): Job =
        action {
            said.value = null
            for (request in requests) {
                val id = services.ids.newId()
                val title = request.name.substringBeforeLast('.').ifBlank { request.name }
                // The real checksum is not known yet, and the column has to be unique.
                store.insert(Document(id, title, "pending:$id", 0, services.clock.nowMillis()))
                start(ImportJob(id, 1, request.name, request.sources))
            }
        }

    /** Imports a changed file as the next version of [id]; the current one stays until that succeeds. */
    fun replace(
        id: String,
        request: ImportRequest,
    ): Job =
        action {
            said.value = null
            val document = store.documents().firstOrNull { it.id == id } ?: return@action
            if (document.state == DocumentState.READY) {
                start(ImportJob(id, document.version + 1, request.name, request.sources))
            }
        }

    fun retry(id: String): Job =
        action {
            said.value = null
            val job = imports.jobs().firstOrNull { it.documentId == id } ?: return@action
            store.documents().firstOrNull { it.id == id && job.version == 1 }?.let {
                store.update(it.copy(state = DocumentState.IMPORTING, error = null))
            }
            start(job.copy(error = null, attempt = 0))
        }

    /** Reads a ready document's pages again, for scans that could not be read before. */
    fun reread(id: String): Job =
        action {
            said.value = null
            pipeline.rereading(id)?.let { start(it) }
        }

    fun cancel(id: String): Job =
        action {
            scheduler.cancel(id)
            pipeline.cancel(id)
        }

    fun remove(id: String): Job =
        action {
            said.value = null
            scheduler.cancel(id)
            pipeline.remove(id)
        }

    private suspend fun start(job: ImportJob) {
        imports.saveJob(job)
        publish()
        scheduler.enqueue(job.documentId)
    }

    private suspend fun publish() {
        pending.value = imports.jobs().associateBy { it.documentId }
        list.value = store.documents()
    }

    private fun action(block: suspend () -> Unit): Job =
        scope.launch(services.dispatchers.io) {
            block()
            publish()
        }
}
