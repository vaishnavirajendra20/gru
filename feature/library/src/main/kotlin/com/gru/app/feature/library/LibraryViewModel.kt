package com.gru.app.feature.library

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.database.LibraryFeed
import com.gru.app.core.ingestion.DocumentImporter
import com.gru.app.core.model.ReadingProgress
import com.gru.app.core.model.SearchHit
import com.gru.app.core.retrieval.EmbeddingIndexer
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val importer: DocumentImporter,
        private val indexer: EmbeddingIndexer,
        private val feed: LibraryFeed,
    ) : ViewModel() {
        val documents = importer.documents

        val index = indexer.status

        init {
            importer.refresh()
            // Every change to the library may bring chunks that have no vector yet.
            viewModelScope.launch {
                importer.documents.collect {
                    indexer.update().join()
                }
            }
        }

        override fun onCleared() {
            // viewModelScope is already cancelled here.
            CoroutineScope(Dispatchers.Default).launch { indexer.release() }
        }

        val jobs = importer.jobs
        val notice = importer.notice

        /** [uris] come from the system file picker; [fallback] is the title when a file has no name. */
        fun import(
            uris: List<Uri>,
            fallback: String,
        ) {
            val resolver = context.contentResolver
            viewModelScope.launch(Dispatchers.IO) { importer.import(uris.map { resolver.request(it, fallback) }) }
        }

        private val folderCut = MutableStateFlow(false)

        /** True when a folder held more files than are taken in one go. */
        val cut: StateFlow<Boolean> = folderCut

        fun importFolder(tree: Uri) {
            viewModelScope.launch(Dispatchers.IO) {
                val found = context.contentResolver.filesIn(tree)
                folderCut.value = found.size >= MAX_FOLDER_FILES
                importer.import(found)
            }
        }

        /** A changed copy of a file becomes the next version of the document [id]. */
        fun replace(
            id: String,
            uri: Uri,
            fallback: String,
        ) {
            viewModelScope.launch(Dispatchers.IO) { importer.replace(id, context.contentResolver.request(uri, fallback)) }
        }

        /** Opens the file of a search result at its page. */
        fun openAt(
            hit: SearchHit,
            open: (String) -> Unit,
        ) {
            viewModelScope.launch {
                feed.save(ReadingProgress(hit.chunk.documentId, hit.chunk.page, System.currentTimeMillis()))
                open(hit.chunk.documentId)
            }
        }

        fun retry(id: String) {
            importer.retry(id)
        }

        fun cancel(id: String) {
            importer.cancel(id)
        }

        fun reread(id: String) {
            importer.reread(id)
        }

        fun remove(id: String) {
            importer.remove(id)
        }
    }
