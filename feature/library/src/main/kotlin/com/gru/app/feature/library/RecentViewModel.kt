package com.gru.app.feature.library

import android.graphics.Bitmap
import android.util.LruCache
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.database.LibraryFeed
import com.gru.app.core.ingestion.PdfPages
import com.gru.app.core.ingestion.readerPdf
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.ReadingProgress
import com.gru.app.core.storage.FileStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import javax.inject.Inject

private const val SHOWN = 10
private const val COVERS = 40
private const val COVER_WIDTH = 240
private const val KEEP_MS = 5_000L

/** A document the student has been reading, and where they were. */
data class RecentRead(
    val document: Document,
    val page: Int,
    val openedAt: Long,
)

/** [progress] is most recently opened first; what was removed, archived or not finished importing is left out. */
fun recentlyRead(
    documents: List<Document>,
    progress: List<ReadingProgress>,
): List<RecentRead> {
    val ready = documents.filter { it.state == DocumentState.READY }.associateBy { it.id }
    return progress
        .mapNotNull { place -> ready[place.documentId]?.let { RecentRead(it, place.page, place.openedAt) } }
        .take(SHOWN)
}

@HiltViewModel
class RecentViewModel
    @Inject
    constructor(
        feed: LibraryFeed,
        private val files: FileStore,
    ) : ViewModel() {
        val recent =
            combine(feed.documents(), feed.progress(), ::recentlyRead)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MS), emptyList())

        private val covers = LruCache<String, Bitmap>(COVERS)

        /** The first page as a small picture; null when it cannot be drawn. */
        suspend fun cover(document: Document): Bitmap? {
            val key = "${document.id}:${document.version}"
            return covers.get(key) ?: withContext(Dispatchers.IO) {
                PdfPages.open(files.readerPdf(document))?.use { it.render(0, COVER_WIDTH) }?.also { covers.put(key, it) }
            }
        }
    }
