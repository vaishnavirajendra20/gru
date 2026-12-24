package com.gru.app.feature.notebook

import com.gru.app.core.storage.NoteJournal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

private const val QUIET_MS = 1_000L
private const val BLOCK = "block-"
private const val TITLE = "title-"

/**
 * Saves typing: at once to the [journal], and to the database after a short pause or when [now] is called. It outlives
 * the screens, so leaving a page does not drop a save.
 */
class Autosave(
    private val journal: NoteJournal,
    private val scope: CoroutineScope,
    private val saveText: suspend (blockId: String, text: String) -> Unit,
    private val saveTitle: suspend (pageId: String, title: String) -> Unit,
) {
    private var waiting: Job? = null
    private val saving = Mutex()

    fun text(
        blockId: String,
        text: String,
    ) = changed(BLOCK + blockId, text)

    fun title(
        pageId: String,
        title: String,
    ) = changed(TITLE + pageId, title)

    /** Saves without waiting, as when the app is left. */
    fun now() {
        waiting?.cancel()
        scope.launch { flush() }
    }

    /** Writes everything in the journal to the database; this is also how a killed app's last words come back. */
    suspend fun flush() =
        saving.withLock {
            journal.all().forEach { (key, text) ->
                save(key, text)
                journal.clear(key, text)
            }
        }

    private suspend fun save(
        key: String,
        text: String,
    ) {
        if (key.startsWith(BLOCK)) saveText(key.removePrefix(BLOCK), text)
        if (key.startsWith(TITLE)) saveTitle(key.removePrefix(TITLE), text)
    }

    private fun changed(
        key: String,
        text: String,
    ) {
        try {
            journal.put(key, text)
        } catch (ignored: IOException) {
            // With no room for the journal, the words go straight to the database.
            scope.launch { saving.withLock { save(key, text) } }
            return
        }
        waiting?.cancel()
        waiting =
            scope.launch {
                delay(QUIET_MS)
                // A save that has started is not cancelled by the next key.
                scope.launch { flush() }
            }
    }
}
