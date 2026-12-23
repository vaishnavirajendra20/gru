package com.gru.app.feature.reader

import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.LibraryFeed
import com.gru.app.core.database.LibraryStore
import com.gru.app.core.ingestion.DocumentImporter
import com.gru.app.core.ingestion.PageBox
import com.gru.app.core.ingestion.PdfPages
import com.gru.app.core.ingestion.PdfPassageLocator
import com.gru.app.core.ingestion.Structures
import com.gru.app.core.ingestion.readerPdf
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentSection
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.model.ReadingProgress
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.included
import com.gru.app.core.modelmanager.LifecycleState
import com.gru.app.core.modelmanager.ModelLifecycle
import com.gru.app.core.modelmanager.ModelManager
import com.gru.app.core.modelmanager.ModelState
import com.gru.app.core.retrieval.EmbeddingIndexer
import com.gru.app.core.retrieval.GroundedAnswerer
import com.gru.app.core.storage.FileStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** The route argument naming the file to open. */
const val DOCUMENT_ID = "documentId"

/** What stands between the student and a reply from the model. */
enum class ModelNote { NONE, NOT_INSTALLED, NOT_LOADED, LOADING, FAILED }

data class OpenFile(
    val title: String = "",
    val pageCount: Int = 0,
    val opening: Boolean = true,
    /** Numbers of the pages whose text may be wrong or is missing. */
    val doubtful: Set<Int> = emptySet(),
    /** Headings to jump to; empty when none were found. */
    val sections: List<DocumentSection> = emptyList(),
)

/** The passage marked in the reader. [boxes] is empty when it could not be found on the page. */
data class Mark(
    val page: Int,
    val boxes: List<PageBox> = emptyList(),
    val searching: Boolean = true,
    /** Counts taps, so that tapping the same citation again scrolls back to it. */
    val request: Int = 0,
    /** A jump from the contents, with no passage to mark. */
    val jump: Boolean = false,
)

@HiltViewModel
class ReaderViewModel
    @Inject
    constructor(
        saved: SavedStateHandle,
        private val importer: DocumentImporter,
        private val files: FileStore,
        private val store: DocumentStore,
        private val structures: Structures,
        private val indexer: EmbeddingIndexer,
        private val models: ModelManager,
        private val feed: LibraryFeed,
        private val library: LibraryStore,
        lifecycle: ModelLifecycle,
        answerer: GroundedAnswerer,
    ) : ViewModel() {
        private val documentId: String = checkNotNull(saved[DOCUMENT_ID])
        private var pages: PdfPages? = null
        private var document: Document? = null

        private val opened = MutableStateFlow(OpenFile())
        val file: StateFlow<OpenFile> = opened.asStateFlow()

        private val marked = MutableStateFlow<Mark?>(null)
        val mark: StateFlow<Mark?> = marked.asStateFlow()
        private var marking: Job? = null

        val index = indexer.status

        val model: StateFlow<ModelNote> =
            combine(models.models, lifecycle.status) { all, status ->
                val language = all.filter { it.model.asset.purpose == ModelPurpose.LANGUAGE }
                when {
                    status.state == LifecycleState.LOADING -> ModelNote.LOADING

                    language.any { it.state is ModelState.Checking || it.state == ModelState.Loading } -> ModelNote.LOADING

                    // A model the app took out of memory by itself comes back with the next question.
                    language.any { it.state == ModelState.Loaded } -> ModelNote.NONE

                    language.any { it.error != null } -> ModelNote.FAILED

                    language.any { it.state == ModelState.Installed } -> ModelNote.NOT_LOADED

                    else -> ModelNote.NOT_INSTALLED
                }
            }.stateIn(viewModelScope, SharingStarted.Eagerly, ModelNote.NONE)

        private val everyFile = MutableStateFlow(false)

        /** Whether a question may use every file chosen in the library, not only the open one. */
        val allFiles: StateFlow<Boolean> = everyFile.asStateFlow()

        private val elsewhere = Channel<String>(Channel.CONFLATED)

        /** Documents to open because an answer pointed into them. */
        val open: Flow<String> = elsewhere.receiveAsFlow()

        val chat = ReaderChat(viewModelScope) { question -> answerer.answer(question, scope()) }

        fun useAllFiles(use: Boolean) {
            everyFile.value = use
        }

        private suspend fun scope(): RetrievalScope =
            if (everyFile.value) {
                RetrievalScope(included(store.documents(), library.filings().first(), library.folders().first()))
            } else {
                RetrievalScope.of(documentId)
            }

        init {
            models.refresh()
            indexer.update()
            viewModelScope.launch {
                // The list is empty until the importer has read it once.
                importer.refresh().join()
                val found = importer.documents.value.firstOrNull { it.id == documentId }
                document = found
                pages = withContext(Dispatchers.IO) { found?.let { PdfPages.open(files.readerPdf(it)) } }
                val doubtful =
                    store
                        .pages(documentId)
                        .filter { it.doubtful }
                        .map { it.number }
                        .toSet()
                opened.value = OpenFile(found?.title.orEmpty(), pages?.count ?: 0, opening = false, doubtful)
                if (found != null) resume()
                // The pages show at once; an older file may need its contents worked out first.
                val sections = found?.let { withContext(Dispatchers.IO) { structures.of(it).sections } }.orEmpty()
                opened.value = opened.value.copy(sections = sections)
            }
        }

        /** Goes back to the page the student left, unless they have already asked for another one. */
        private suspend fun resume() {
            val page = feed.progressOf(documentId)?.page ?: 1
            if (page > 1 && marked.value == null) goTo(page)
            seen(page)
        }

        /** [page] is at the top of the screen. */
        fun seen(page: Int) {
            viewModelScope.launch {
                if (document != null) feed.save(ReadingProgress(documentId, page, System.currentTimeMillis()))
            }
        }

        suspend fun render(
            index: Int,
            width: Int,
        ): Bitmap? = withContext(Dispatchers.Default) { pages?.render(index, width) }

        /** True when [hit] is in this file; otherwise its file is opened at its page. */
        fun show(hit: SearchHit): Boolean {
            if (hit.chunk.documentId != documentId) {
                viewModelScope.launch {
                    feed.save(ReadingProgress(hit.chunk.documentId, hit.chunk.page, System.currentTimeMillis()))
                    elsewhere.send(hit.chunk.documentId)
                }
                return false
            }
            marking?.cancel()
            val page = hit.chunk.page
            val request = (marked.value?.request ?: 0) + 1
            marked.value = Mark(page, request = request)
            marking =
                viewModelScope.launch {
                    val boxes =
                        withContext(Dispatchers.IO) {
                            document?.let { PdfPassageLocator.locate(files.readerPdf(it), page, hit.chunk.text) }.orEmpty()
                        }
                    marked.value = Mark(page, boxes, searching = false, request = request)
                }
            return true
        }

        fun goTo(page: Int) {
            marking?.cancel()
            marked.value = Mark(page, searching = false, request = (marked.value?.request ?: 0) + 1, jump = true)
        }

        fun loadModel() {
            val installed =
                models.models.value.firstOrNull {
                    it.model.asset.purpose == ModelPurpose.LANGUAGE && it.state == ModelState.Installed
                }
            if (installed != null) models.load(installed.model.asset.id)
        }

        override fun onCleared() {
            pages?.close()
            // viewModelScope is already cancelled here.
            CoroutineScope(Dispatchers.Default).launch { indexer.release() }
        }
    }
