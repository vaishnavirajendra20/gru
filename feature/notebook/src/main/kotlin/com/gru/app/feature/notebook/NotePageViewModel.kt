package com.gru.app.feature.notebook

import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.common.AppResult
import com.gru.app.core.common.Clock
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.LibraryFeed
import com.gru.app.core.database.NoteBlockStore
import com.gru.app.core.database.NotebookStore
import com.gru.app.core.database.append
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.NoteBlock
import com.gru.app.core.model.NotePage
import com.gru.app.core.model.NoteSnapshot
import com.gru.app.core.model.ReadingProgress
import com.gru.app.core.model.SourceLink
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import javax.inject.Inject

/** The route arguments naming the notebook and, optionally, the page to start on. */
const val NOTEBOOK_ID = "notebookId"
const val PAGE_ID = "pageId"

/** The page on screen. [page] is null until it has been read. */
data class OpenPage(
    val page: NotePage? = null,
    val number: Int = 0,
    val count: Int = 0,
    val blocks: List<NoteBlock> = emptyList(),
    val pages: List<NotePage> = emptyList(),
)

@HiltViewModel
class NotePageViewModel
    @Inject
    constructor(
        saved: SavedStateHandle,
        private val notebooks: NotebookStore,
        documents: DocumentStore,
        files: FileStore,
        private val feed: LibraryFeed,
        private val autosave: Autosave,
        ids: IdGenerator,
        clock: Clock,
        blocks: NoteBlockStore,
        ink: InkStore,
    ) : ViewModel() {
        private val notebookId: String = checkNotNull(saved[NOTEBOOK_ID])
        private val wanted = MutableStateFlow<String?>(saved[PAGE_ID])
        private val typed = Typed(autosave)

        /** The page whose opening state has been kept; a new title or paper does not keep it again. */
        private var keptPage: String? = null

        @OptIn(ExperimentalCoroutinesApi::class)
        val open: StateFlow<OpenPage> =
            combine(
                flow {
                    // With no room left, the words stay in the journal and the page still opens.
                    runCatching { autosave.flush() }
                    emitAll(notebooks.pages(notebookId))
                },
                wanted,
            ) { pages, id ->
                pages to (pages.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: 0)
            }.flatMapLatest { (pages, at) ->
                val page = pages.getOrNull(at) ?: return@flatMapLatest flow { emit(OpenPage()) }
                flow {
                    // The page as it was on opening can be brought back.
                    // With no room for the copy the page still opens.
                    if (keptPage != page.id) runCatching { blocks.snapshot(page.id, clock.nowMillis()) }
                    keptPage = page.id
                    blocks.blocks(page.id).collect { emit(OpenPage(page, at + 1, pages.size, it, pages)) }
                }
            }.stateIn(viewModelScope, SharingStarted.Eagerly, OpenPage())

        val words get() = typed

        val content = PageContent(notebookId, blocks, files, ids::newId, clock::nowMillis)

        val drawings = Drawings(notebookId, blocks, ink, ids::newId, clock::nowMillis)

        /** The titles of the library's files, for the links on the page. */
        val titles: StateFlow<Map<String, String>> =
            flow { emit(documents.documents().associate { it.id to it.title }) }
                .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

        private val elsewhere = Channel<String>(Channel.CONFLATED)

        /** Files to open because a link on the page was followed. */
        val openFile: Flow<String> = elsewhere.receiveAsFlow()

        private val newId = ids::newId

        fun go(number: Int) {
            autosave.now()
            open.value.pages
                .getOrNull(number - 1)
                ?.let { wanted.value = it.id }
        }

        fun addPage() {
            val now = open.value
            val page =
                NotePage(
                    newId(),
                    notebookId,
                    (now.pages.lastOrNull()?.position ?: -1) + 1,
                    template = now.page?.template ?: return,
                )
            viewModelScope.launch {
                notebooks.save(page)
                wanted.value = page.id
            }
        }

        /** A notebook keeps at least one page. */
        fun deletePage() {
            val now = open.value
            val page = now.page ?: return
            if (now.count < 2) return
            wanted.value = now.pages.getOrNull(if (now.number == 1) 1 else now.number - 2)?.id
            viewModelScope.launch { notebooks.deletePage(page.id) }
        }

        /** Puts an answer of the tutor on the page, labelled as AI-written (plan T4.8.2). */
        fun keepAnswer(text: String) = append(BlockKind.AI, text, null)

        /** Words dropped on the page: an excerpt if they say which file they are from, typed text if not. */
        fun drop(
            text: String,
            link: SourceLink?,
        ) = append(if (link == null) BlockKind.TEXT else BlockKind.EXCERPT, text, link)

        private fun append(
            kind: BlockKind,
            text: String,
            link: SourceLink?,
        ) {
            val page = open.value.page ?: return
            viewModelScope.launch { content.add(page.id, kind, text, link) }
        }

        /**
         * Runs a change to the page. Not in the screen's own scope: there, one failed save (a full disk) would cancel
         * the whole screen and leave it frozen.
         */
        fun act(work: suspend () -> Unit) {
            viewModelScope.launch { work() }
        }

        fun change(page: NotePage) {
            viewModelScope.launch { notebooks.save(page.copy(title = typed.titles[page.id] ?: page.title)) }
        }

        fun follow(link: SourceLink) {
            val documentId = link.documentId ?: return
            viewModelScope.launch {
                feed.save(ReadingProgress(documentId, link.page, System.currentTimeMillis()))
                elsewhere.send(documentId)
            }
        }

        override fun onCleared() = autosave.now()
    }

/** What has been typed on this screen; it is ahead of the database by up to the autosave pause. */
class Typed(
    private val autosave: Autosave,
) {
    val blocks = mutableStateMapOf<String, String>()
    val titles = mutableStateMapOf<String, String>()

    fun block(
        id: String,
        text: String,
    ) {
        blocks[id] = text
        autosave.text(id, text)
    }

    fun title(
        pageId: String,
        text: String,
    ) {
        titles[pageId] = text
        autosave.title(pageId, text)
    }

    fun saveNow() = autosave.now()

    suspend fun settle() {
        autosave.flush()
        blocks.clear()
    }
}

/** Adding to, removing from and restoring a page. */
class PageContent(
    private val notebookId: String,
    private val store: NoteBlockStore,
    private val files: FileStore,
    private val newId: () -> String,
    private val now: () -> Long,
) {
    suspend fun add(
        pageId: String,
        kind: BlockKind,
        text: String,
        link: SourceLink?,
    ) = store.append(pageId, listOf(NoteBlock(newId(), pageId, 0, kind, text, link = link)))

    suspend fun addText(pageId: String) = store.append(pageId, listOf(NoteBlock(newId(), pageId, 0, BlockKind.TEXT)))

    /** False if the picture could not be copied in. */
    suspend fun addPicture(
        pageId: String,
        open: () -> InputStream?,
    ): Boolean {
        val id = newId()
        val name = "$notebookId/$id"
        val copied =
            withContext(Dispatchers.IO) {
                runCatching { open()?.use { files.write(StorageArea.NOTEBOOKS, name, it) } }.getOrNull()
            }
        if (copied !is AppResult.Ok || decode(copied.value.file, 1) == null) {
            files.delete(StorageArea.NOTEBOOKS, name)
            return false
        }
        store.append(pageId, listOf(NoteBlock(id, pageId, 0, BlockKind.IMAGE, image = name)))
        return true
    }

    /** The picture's file stays, so that an earlier version of the page still has it. */
    suspend fun remove(block: NoteBlock) {
        store.snapshot(block.pageId, now())
        store.delete(block.id)
    }

    fun picture(name: String) = files.resolve(StorageArea.NOTEBOOKS, name)

    suspend fun versions(pageId: String): List<NoteSnapshot> = store.snapshots(pageId)

    suspend fun restore(
        pageId: String,
        version: NoteSnapshot,
    ) = store.restore(pageId, version.id, now())
}
