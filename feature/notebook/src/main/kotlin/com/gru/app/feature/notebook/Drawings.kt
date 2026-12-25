package com.gru.app.feature.notebook

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.gru.app.core.database.NoteBlockStore
import com.gru.app.core.database.append
import com.gru.app.core.handwriting.HandwritingRecords
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.InkSheet
import com.gru.app.core.model.NoteBlock
import com.gru.app.core.model.PageBox
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A drawing that is open. */
class Drawing(
    val session: InkSession,
    /** Which drawing this is, for the records of what was read from it. */
    val key: HandwritingRecords.Key,
    fingerDraws: Boolean,
) {
    /** The line of writing an answer is about, to be marked on the sheet. */
    var highlight by mutableStateOf<PageBox?>(null)

    /** Shows the strokes as they were first drawn; nothing can be drawn meanwhile. */
    var asFirstDrawn by mutableStateOf(false)
    val viewport = InkViewport()
    val touch = InkTouch(session, viewport).also { it.fingerDraws = fingerDraws }
}

/**
 * Starting, opening and closing drawings. The first change of a sitting goes to a new file, so that earlier versions
 * of the page keep the ink they had.
 */
class Drawings(
    private val notebookId: String,
    private val store: NoteBlockStore,
    private val ink: InkStore,
    private val newId: () -> String,
    private val now: () -> Long,
) {
    private val shown = MutableStateFlow<Drawing?>(null)

    val open: StateFlow<Drawing?> = shown
    val saveFailed get() = ink.failed

    /** False if the drawing could not be made, as when storage is full. */
    suspend fun add(
        pageId: String,
        fingerDraws: Boolean,
    ): Boolean {
        val id = newId()
        val block = NoteBlock(id, pageId, 0, BlockKind.INK, image = "$notebookId/$id")
        ink.save(checkNotNull(block.image), InkSheet()) {
            store.append(pageId, listOf(block))
        }
        ink.flush()
        return start(store.of(pageId).firstOrNull { it.id == id } ?: return false, fingerDraws)
    }

    /** False if the drawing's file cannot be read; it is left as it is. */
    suspend fun start(
        block: NoteBlock,
        fingerDraws: Boolean,
    ): Boolean {
        val sheet = block.image?.let { ink.load(it) } ?: return false
        var name: String? = null
        val session =
            InkSession(sheet, now) { changed ->
                val known = name
                if (known != null) {
                    ink.save(known, changed)
                } else {
                    val new = "$notebookId/${newId()}"
                    name = new
                    ink.save(new, changed) {
                        store.snapshot(block.pageId, now())
                        store.save(listOf(block.copy(image = new)))
                    }
                }
            }
        shown.value = Drawing(session, HandwritingRecords.Key(notebookId, block.id), fingerDraws)
        return true
    }

    fun close() {
        shown.value = null
    }

    suspend fun read(name: String): InkSheet? = ink.load(name)
}
