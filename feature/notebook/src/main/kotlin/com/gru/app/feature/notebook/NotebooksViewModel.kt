package com.gru.app.feature.notebook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.LibraryStore
import com.gru.app.core.database.NotebookStore
import com.gru.app.core.database.create
import com.gru.app.core.model.Folder
import com.gru.app.core.model.NoteHit
import com.gru.app.core.model.Notebook
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The notebooks shown and the folders they may be in. A null [notebooks] is still being read. */
data class Shelf(
    val notebooks: List<Notebook>? = null,
    val folders: List<Folder> = emptyList(),
    /** Shows only this folder's notebooks; null shows all. */
    val folderId: String? = null,
)

@HiltViewModel
class NotebooksViewModel
    @Inject
    constructor(
        private val store: NotebookStore,
        private val library: LibraryStore,
        private val files: FileStore,
        private val autosave: Autosave,
        private val ids: IdGenerator,
        val exports: NotebookExports,
    ) : ViewModel() {
        private val folder = MutableStateFlow<String?>(null)

        val shelf: StateFlow<Shelf> =
            combine(store.notebooks(), library.folders(), folder) { notebooks, folders, chosen ->
                val within = chosen?.takeIf { id -> folders.any { it.id == id } }
                Shelf(notebooks.filter { within == null || it.folderId == within }, folders, within)
            }.stateIn(viewModelScope, SharingStarted.Eagerly, Shelf())

        private val words = MutableStateFlow("")
        val query: StateFlow<String> = words.asStateFlow()

        @OptIn(ExperimentalCoroutinesApi::class)
        val hits: StateFlow<List<NoteHit>> =
            combine(words, store.notebooks()) { query, _ -> query }
                .mapLatest { store.search(it) }
                .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

        init {
            // Words typed just before the app was killed are still in the journal.
            viewModelScope.launch { autosave.flush() }
        }

        fun search(text: String) {
            words.value = text
        }

        fun show(folderId: String?) {
            folder.value = folderId
        }

        /** A new notebook on the shelf of [folderId]; null puts it in no folder. */
        fun create(
            name: String,
            folderId: String?,
        ) {
            if (name.isBlank()) return
            viewModelScope.launch { store.create(name.trim(), folderId, ids::newId) }
        }

        fun newFolder(name: String) {
            if (name.isBlank()) return
            viewModelScope.launch { library.save(Folder(ids.newId(), name.trim())) }
        }

        /** Saves a new name or folder. */
        fun change(notebook: Notebook) {
            if (notebook.name.isBlank()) return
            viewModelScope.launch { store.save(notebook.copy(name = notebook.name.trim())) }
        }

        fun delete(notebook: Notebook) {
            viewModelScope.launch {
                store.delete(notebook.id)
                files.delete(StorageArea.NOTEBOOKS, notebook.id)
            }
        }
    }
