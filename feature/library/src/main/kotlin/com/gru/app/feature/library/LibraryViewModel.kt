package com.gru.app.feature.library

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.ingestion.DocumentImporter
import com.gru.app.core.model.SearchHit
import com.gru.app.core.retrieval.EmbeddingIndexer
import com.gru.app.core.retrieval.HybridRetriever
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What is in the search box and what it found. */
data class SearchState(
    val query: String = "",
    val hits: List<SearchHit> = emptyList(),
)

@HiltViewModel
class LibraryViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val importer: DocumentImporter,
        private val retriever: HybridRetriever,
        private val indexer: EmbeddingIndexer,
    ) : ViewModel() {
        val documents = importer.documents

        private val searched = MutableStateFlow(SearchState())
        val search: StateFlow<SearchState> = searched.asStateFlow()
        private var searching: Job? = null

        fun search(query: String) {
            searching?.cancel()
            searched.value = searched.value.copy(query = query)
            searching =
                viewModelScope.launch {
                    searched.value = SearchState(query, retriever.search(query))
                }
        }

        val index = indexer.status

        init {
            importer.refresh()
            // Every change to the library may bring chunks that have no vector yet.
            viewModelScope.launch {
                importer.documents.collect {
                    indexer.update().join()
                    search(searched.value.query)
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

        fun importFolder(tree: Uri) {
            viewModelScope.launch(Dispatchers.IO) { importer.import(context.contentResolver.filesIn(tree)) }
        }

        /** A changed copy of a file becomes the next version of the document [id]. */
        fun replace(
            id: String,
            uri: Uri,
            fallback: String,
        ) {
            viewModelScope.launch(Dispatchers.IO) { importer.replace(id, context.contentResolver.request(uri, fallback)) }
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
            val removing = importer.remove(id)
            viewModelScope.launch {
                removing.join()
                search(searched.value.query)
            }
        }
    }
