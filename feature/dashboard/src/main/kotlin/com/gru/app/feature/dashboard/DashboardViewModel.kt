package com.gru.app.feature.dashboard

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.database.LibraryFeed
import com.gru.app.core.database.LibraryStore
import com.gru.app.core.ingestion.DocumentImporter
import com.gru.app.core.ingestion.PdfPages
import com.gru.app.core.ingestion.readerPdf
import com.gru.app.core.model.Document
import com.gru.app.core.model.lineage
import com.gru.app.core.modelmanager.CloudAccess
import com.gru.app.core.modelmanager.ModelManager
import com.gru.app.core.retrieval.EmbeddingIndexer
import com.gru.app.core.storage.FileStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import javax.inject.Inject

private const val KEEP_MS = 5_000L
private const val COVER_WIDTH = 240

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel
    @Inject
    constructor(
        private val feed: LibraryFeed,
        private val importer: DocumentImporter,
        private val models: ModelManager,
        private val indexer: EmbeddingIndexer,
        private val cloud: CloudAccess,
        private val library: LibraryStore,
        private val files: FileStore,
    ) : ViewModel() {
        private val attempt = MutableStateFlow(0)

        val state: StateFlow<DashboardState> =
            attempt
                .flatMapLatest { follow() }
                .combine(cloud.state) { shown, on ->
                    val name = on.provider?.label?.takeIf { on.enabled }
                    if (shown is DashboardState.Content) shown.copy(cloud = name) else shown
                }.combine(folderNames()) { shown, names ->
                    val reading = (shown as? DashboardState.Content)?.reading
                    if (reading == null) shown else shown.copy(reading = reading.copy(folder = names[reading.id]))
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MS), DashboardState.Loading)

        init {
            refresh()
        }

        fun retry() {
            refresh()
            attempt.value++
        }

        /** Picks up unfinished imports and looks at which models are on the device. */
        private fun refresh() {
            importer.refresh()
            models.refresh()
            indexer.update()
        }

        /** The first page as a small picture; null when it cannot be drawn. */
        suspend fun cover(document: Document): Bitmap? =
            withContext(Dispatchers.IO) {
                runCatching { PdfPages.open(files.readerPdf(document))?.use { it.render(0, COVER_WIDTH) } }.getOrNull()
            }

        /** Document id to the name of its folder; a failure here only leaves the names off. */
        private fun folderNames(): Flow<Map<String, String>> =
            combine(library.folders(), library.filings()) { folders, filings ->
                filings
                    .mapValues { (_, filing) -> folders.lineage(filing.folderId).reversed().joinToString(" / ") { it.name } }
                    .filterValues { it.isNotEmpty() }
            }.catch { emit(emptyMap()) }

        private fun follow(): Flow<DashboardState> =
            combine<_, _, _, _, _, DashboardState>(
                feed.documents(),
                feed.jobs(),
                feed.progress(),
                models.models,
                indexer.status,
                ::dashboardOf,
            ).catch { emit(DashboardState.Failed) }
    }
