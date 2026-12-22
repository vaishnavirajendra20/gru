package com.gru.app.feature.library

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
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
        val status = importer.status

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

        /** [uri] comes from the system file picker; [fallback] is the title when the file has no name. */
        fun import(
            uri: Uri,
            fallback: String,
        ) {
            val resolver = context.contentResolver
            importer.import(nameOf(resolver, uri) ?: fallback) { resolver.openInputStream(uri) }
        }

        fun retry(id: String) {
            importer.retry(id)
        }

        fun remove(id: String) {
            val removing = importer.remove(id)
            viewModelScope.launch {
                removing.join()
                search(searched.value.query)
            }
        }

        private fun nameOf(
            resolver: ContentResolver,
            uri: Uri,
        ): String? =
            resolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
                ?.removeSuffix(".pdf")
                ?.takeIf { it.isNotBlank() }
    }
