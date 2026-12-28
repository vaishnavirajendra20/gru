package com.gru.app.feature.reader

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.AnnotationStore
import com.gru.app.core.database.ChunkContext
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.LibraryFeed
import com.gru.app.core.database.LibraryStore
import com.gru.app.core.database.NoteBlockStore
import com.gru.app.core.database.NotebookStore
import com.gru.app.core.ingestion.DocumentImporter
import com.gru.app.core.ingestion.Structures
import com.gru.app.core.ingestion.readerPdf
import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentSection
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.model.PageBox
import com.gru.app.core.model.ReadingProgress
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.SessionChats
import com.gru.app.core.model.SourceRef
import com.gru.app.core.model.StudyAction
import com.gru.app.core.model.included
import com.gru.app.core.modelmanager.CloudAccess
import com.gru.app.core.modelmanager.LifecycleState
import com.gru.app.core.modelmanager.ModelLifecycle
import com.gru.app.core.modelmanager.ModelManager
import com.gru.app.core.modelmanager.ModelState
import com.gru.app.core.retrieval.EmbeddingIndexer
import com.gru.app.core.storage.FileStore
import com.gru.app.core.teaching.ActionContext
import com.gru.app.core.teaching.ActionDispatcher
import com.gru.app.core.teaching.Signals
import com.gru.app.core.teaching.TeachingSettings
import com.gru.app.core.teaching.result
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

/** The optional route argument: words to search the file for, with the page to start from saved as the place. */
const val FIND = "find"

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
    /** The version of the file on screen; annotations of an earlier one were not found in it. */
    val version: Int = 1,
)

/** The passage marked in the reader. [boxes] is empty when it could not be found on the page. */
data class Mark(
    val page: Int,
    val boxes: List<PageBox> = emptyList(),
    val searching: Boolean = true,
    /** Counts taps, so that tapping the same citation again scrolls back to it. */
    val request: Int = 0,
    /** A jump to a page or a search hit; nothing is wrong if [boxes] is empty. */
    val jump: Boolean = false,
    /** False to scroll to [boxes] without colouring them, where they have a colour of their own. */
    val drawn: Boolean = true,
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
        chunks: ChunkContext,
        lifecycle: ModelLifecycle,
        cloud: CloudAccess,
        dispatcher: ActionDispatcher,
        val teaching: TeachingSettings,
        annotationStore: AnnotationStore,
        ids: IdGenerator,
        notebooks: NotebookStore,
        noteBlocks: NoteBlockStore,
        private val history: SessionChats,
    ) : ViewModel() {
        private val documentId: String = checkNotNull(saved[DOCUMENT_ID])
        internal val pages = ReaderPages(store)
        private var document: Document? = null

        val place = ReaderPlace(documentId, feed, viewModelScope)
        val annotations =
            ReaderAnnotations(documentId, annotationStore, viewModelScope, ids::newId) { document?.version ?: 1 }
        val selection =
            ReaderSelection(viewModelScope, chunks) {
                document?.let { open -> Selectable(open.id, open.title, { storedText(it) }, pages::text) }
            }
        val notes = ReaderNotes(notebooks, noteBlocks, viewModelScope, ids::newId)
        val find = ReaderFind(viewModelScope, { store.pages(documentId) }, ::showHit)

        private val opened = MutableStateFlow(OpenFile())
        val file: StateFlow<OpenFile> = opened.asStateFlow()

        private val marked = MutableStateFlow<Mark?>(null)
        val mark: StateFlow<Mark?> = marked.asStateFlow()
        private var marking: Job? = null

        val index = indexer.status

        val model: StateFlow<ModelNote> =
            combine(models.models, lifecycle.status, cloud.state) { all, status, online ->
                val language = all.filter { it.model.asset.purpose == ModelPurpose.LANGUAGE }
                when {
                    // With the cloud on, a question can be asked without any model loaded here.
                    online.enabled -> ModelNote.NONE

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

        val chat =
            ReaderChat(viewModelScope, history.of(documentId).filterIsInstance<ChatTurn>()) { turn ->
                dispatcher.result(contextFor(turn))
            }

        val actions = ChatDispatcher(chat, dispatcher::handles)

        val voice =
            ReaderVoice(viewModelScope, chat, actions, { selection.state.value }) {
                val number = place.current.page
                SourceRef(documentId, opened.value.title, number, emptyList()) to storedText(number)
            }

        /** A typed question is a request too; one about marked words carries them. */
        private suspend fun contextFor(turn: ChatTurn): ActionContext {
            val request =
                turn.request ?: ActionRequest(
                    StudyAction.ASK,
                    SourceRef(documentId, opened.value.title, place.current.page, emptyList()),
                    turn.about.orEmpty(),
                    surrounding = "",
                    question = turn.question,
                    help = turn.help,
                    tried = turn.tried,
                )
            return ActionContext(
                request.copy(teachingMode = teaching.mode.value.id, depth = turn.depth),
                scope(),
                signals = Signals(level = teaching.estimate, levelChosen = teaching.level.value != null),
                recent = chat.turns.value.exchanges(),
            )
        }

        /** Scrolls to words that need no marking of their own: an annotation has its colour, a selection its blue. */
        fun showBoxes(
            page: Int,
            boxes: List<PageBox>,
            drawn: Boolean = false,
        ) {
            marking?.cancel()
            val request = (marked.value?.request ?: 0) + 1
            marked.value = Mark(page, boxes, searching = false, request = request, jump = true, drawn = drawn)
        }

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
                found?.let { pages.open(it, files.readerPdf(it)) }
                if (found != null) place.restore()
                val doubtful =
                    store
                        .pages(documentId)
                        .filter { it.doubtful }
                        .map { it.number }
                        .toSet()
                opened.value =
                    OpenFile(found?.title.orEmpty(), pages.count, opening = false, doubtful, version = found?.version ?: 1)
                saved.get<String>(FIND)?.takeIf(String::isNotBlank)?.let { find.search(it, place.current.page) }
                // The pages show at once; an older file may need its contents worked out first.
                val sections = found?.let { withContext(Dispatchers.IO) { structures.of(it).sections } }.orEmpty()
                opened.value = opened.value.copy(sections = sections)
            }
        }

        private suspend fun storedText(page: Int) =
            store
                .pages(documentId)
                .firstOrNull { it.number == page }
                ?.text
                .orEmpty()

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
                    marked.value = Mark(page, passageBoxes(page, hit.chunk.text), searching = false, request = request)
                }
            return true
        }

        /** A scanned page has no text in the file, so the passage is looked for in its recognised lines. */
        private suspend fun passageBoxes(
            page: Int,
            passage: String,
        ): List<PageBox> {
            val text = pages.text(page)
            return text.find(passage).firstOrNull()?.let(text::boxes) ?: emptyList()
        }

        private suspend fun showHit(
            hit: FindHit,
            query: String,
        ) {
            marking?.cancel()
            val text = pages.text(hit.page)
            val places = text.find(query)
            val boxes = (places.getOrNull(hit.nth) ?: places.firstOrNull())?.let(text::boxes).orEmpty()
            marked.value = Mark(hit.page, boxes, searching = false, request = (marked.value?.request ?: 0) + 1, jump = true)
        }

        fun goTo(page: Int) {
            marking?.cancel()
            val within = page.coerceIn(1, maxOf(1, file.value.pageCount))
            marked.value = Mark(within, searching = false, request = (marked.value?.request ?: 0) + 1, jump = true)
        }

        fun loadModel() {
            val installed =
                models.models.value.firstOrNull {
                    it.model.asset.purpose == ModelPurpose.LANGUAGE && it.state == ModelState.Installed
                }
            if (installed != null) models.load(installed.model.asset.id)
        }

        override fun onCleared() {
            history.keep(documentId, chat.turns.value)
            pages.close()
            // viewModelScope is already cancelled here.
            CoroutineScope(Dispatchers.Default).launch { indexer.release() }
        }
    }
