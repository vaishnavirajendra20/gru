package com.gru.app.feature.reader

import com.gru.app.core.database.LibraryFeed
import com.gru.app.core.model.Bookmark
import com.gru.app.core.model.ReadingProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Scrolling moves the place all the time; it is written once it has settled.
private const val SETTLE_MS = 300L
private const val MILLIS = 1000L

/** Where the top of the screen is: a page from 1, and how far down that page as a share of its height. */
data class Place(
    val page: Int = 1,
    val scroll: Float = 0f,
)

/** The student's place, time and bookmarks in one document. */
class ReaderPlace(
    private val documentId: String,
    private val feed: LibraryFeed,
    private val scope: CoroutineScope,
) {
    var current = Place()
        private set
    private var saving: Job? = null

    val bookmarks =
        feed
            .bookmarks(documentId)
            .map { all -> all.map { it.page } }
            .stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Reads the saved place; call once, before the pages are shown. */
    suspend fun restore() {
        feed.progressOf(documentId)?.let { current = Place(it.page, it.scroll) }
        save()
    }

    fun move(place: Place) {
        current = place
        saving?.cancel()
        saving =
            scope.launch {
                delay(SETTLE_MS)
                save()
            }
    }

    /** Adds the time the document was on screen, and keeps the place; may be called as the screen is left. */
    fun leave(millis: Long) {
        saving?.cancel()
        CoroutineScope(Dispatchers.Default).launch {
            save()
            if (millis >= MILLIS) feed.addTime(documentId, millis / MILLIS)
        }
    }

    fun bookmark(page: Int) {
        val on = page !in bookmarks.value
        scope.launch { feed.setBookmark(Bookmark(documentId, page, System.currentTimeMillis()), on) }
    }

    private suspend fun save() = feed.save(ReadingProgress(documentId, current.page, System.currentTimeMillis(), current.scroll))
}
