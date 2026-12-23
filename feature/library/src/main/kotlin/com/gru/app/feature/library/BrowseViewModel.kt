package com.gru.app.feature.library

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.LibraryStore
import com.gru.app.core.ingestion.LibraryExport
import com.gru.app.core.model.Document
import com.gru.app.core.model.Filing
import com.gru.app.core.model.Folder
import com.gru.app.core.model.LibraryQuery
import com.gru.app.core.model.SearchFilter
import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.canMove
import com.gru.app.core.retrieval.HybridRetriever
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

/** How many more documents are read each time the end of the list comes into view. */
const val PAGE_SIZE = 50

private const val KEEP_MS = 5_000L

/** What the student has chosen to look at. */
data class Browse(
    val folderId: String? = null,
    val filters: LibraryQuery = LibraryQuery(),
    val search: String = "",
    val limit: Int = PAGE_SIZE,
) {
    /** A search or a filter looks in every folder; otherwise only the open one is listed. */
    val query: LibraryQuery
        get() {
            val everywhere =
                search.isNotBlank() || filters.subject != null || filters.tag != null || filters.type != null || filters.archived
            return filters.copy(folderId = folderId, anyFolder = everywhere, title = search)
        }
}

data class BrowseState(
    val browse: Browse = Browse(),
    val documents: List<Document> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val filings: Map<String, Filing> = emptyMap(),
    /** Passages matching the search, from the documents the filters allow. */
    val hits: List<SearchHit> = emptyList(),
)

enum class ExportResult { NONE, DONE, FAILED }

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BrowseViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val library: LibraryStore,
        private val retriever: HybridRetriever,
        private val exporter: LibraryExport,
        private val ids: IdGenerator,
    ) : ViewModel() {
        private val browse = MutableStateFlow(Browse())

        val state: StateFlow<BrowseState> =
            browse
                .flatMapLatest { at ->
                    combine(library.page(at.query, at.limit), library.folders(), library.filings()) { documents, folders, filings ->
                        BrowseState(at, documents, folders, filings, hits(at))
                    }
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MS), BrowseState())

        private val exported = MutableStateFlow(ExportResult.NONE)
        val export: StateFlow<ExportResult> = exported.asStateFlow()

        private suspend fun hits(at: Browse): List<SearchHit> =
            if (at.search.isBlank()) {
                emptyList()
            } else {
                retriever.search(at.search, filter = SearchFilter(documents = library.ids(at.query)))
            }

        /** A change of folder, filter or search starts from the first page again. */
        fun change(edit: (Browse) -> Browse) = browse.update { edit(it).copy(limit = PAGE_SIZE) }

        fun more() = browse.update { it.copy(limit = it.limit + PAGE_SIZE) }

        fun newFolder(name: String) {
            if (name.isBlank()) return
            viewModelScope.launch { library.save(Folder(ids.newId(), name.trim(), browse.value.folderId)) }
        }

        /** Renames, moves or leaves out a folder; a move into itself is ignored. Its id and contents stay. */
        fun save(folder: Folder) {
            if (folder.name.isBlank() || !state.value.folders.canMove(folder.id, folder.parentId)) return
            viewModelScope.launch { library.save(folder.copy(name = folder.name.trim())) }
        }

        fun removeFolder(id: String) {
            viewModelScope.launch { library.removeFolder(id) }
        }

        fun file(filing: Filing) {
            viewModelScope.launch { library.file(filing) }
        }

        suspend fun footprint(documentId: String) = library.footprint(documentId)

        /** [target] is where the system file picker said to write; a null [documents] is the whole library. */
        fun export(
            target: Uri,
            documents: Set<String>?,
        ) {
            exported.value = ExportResult.NONE
            viewModelScope.launch(Dispatchers.IO) {
                exported.value =
                    try {
                        context.contentResolver.openOutputStream(target, "wt")?.let { exporter.write(documents, it) }?.let {
                            ExportResult.DONE
                        } ?: ExportResult.FAILED
                    } catch (ignored: IOException) {
                        ExportResult.FAILED
                    } catch (ignored: SecurityException) {
                        ExportResult.FAILED
                    }
            }
        }
    }
