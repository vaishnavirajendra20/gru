package com.gru.app.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.database.LibraryFeed
import com.gru.app.core.ingestion.DocumentImporter
import com.gru.app.core.modelmanager.CloudAccess
import com.gru.app.core.modelmanager.ModelManager
import com.gru.app.core.retrieval.EmbeddingIndexer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

private const val KEEP_MS = 5_000L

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
    ) : ViewModel() {
        private val attempt = MutableStateFlow(0)

        val state: StateFlow<DashboardState> =
            attempt
                .flatMapLatest { follow() }
                .combine(cloud.state) { shown, on ->
                    val name = on.provider?.label?.takeIf { on.enabled }
                    if (shown is DashboardState.Content) shown.copy(cloud = name) else shown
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
