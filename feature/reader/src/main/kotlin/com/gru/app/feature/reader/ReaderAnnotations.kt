package com.gru.app.feature.reader

import com.gru.app.core.database.AnnotationStore
import com.gru.app.core.model.AnnotationType
import com.gru.app.core.model.HighlightColour
import com.gru.app.core.model.PageAnnotation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The annotation being looked at. A [fresh] one is a note still being written, not saved yet. */
data class OpenAnnotation(
    val annotation: PageAnnotation,
    val fresh: Boolean = false,
)

/** The highlights and notes of one document. [version] is the version of the file on screen. */
class ReaderAnnotations(
    private val documentId: String,
    private val store: AnnotationStore,
    private val scope: CoroutineScope,
    private val newId: () -> String,
    private val version: () -> Int,
) {
    val all: StateFlow<List<PageAnnotation>> =
        store.annotations(documentId).stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val looking = MutableStateFlow<OpenAnnotation?>(null)
    val opened: StateFlow<OpenAnnotation?> = looking.asStateFlow()

    /** Marking words that are already marked the same way changes their colour, so that marks do not pile up. */
    fun mark(
        selection: Selection,
        type: AnnotationType,
        colour: HighlightColour,
    ) {
        val now = System.currentTimeMillis()
        val there = same(selection) { it.type == type }
        val made = there?.copy(colour = colour, updatedAt = now) ?: draft(selection, type, colour, now)
        scope.launch { store.save(made) }
    }

    /** Opens a note on the selected words: the one already there, or a new one that is saved only when asked. */
    fun note(selection: Selection) {
        val there = same(selection) { true }
        looking.value =
            if (there != null) {
                OpenAnnotation(there)
            } else {
                OpenAnnotation(draft(selection, AnnotationType.NOTE, HighlightColour.YELLOW, System.currentTimeMillis()), fresh = true)
            }
    }

    fun open(annotation: PageAnnotation) {
        looking.value = OpenAnnotation(annotation)
    }

    /** Opens what is marked at a point of [page], the newest if several are; false when nothing is. */
    fun openAt(
        page: Int,
        x: Float,
        y: Float,
    ): Boolean {
        val hit = all.value.lastOrNull { it.version == version() && it.page == page && it.contains(x, y) } ?: return false
        open(hit)
        return true
    }

    fun close() {
        looking.value = null
    }

    fun save(
        note: String,
        colour: HighlightColour,
    ) {
        val open = looking.value ?: return
        close()
        val changed = open.annotation.copy(note = note.trim(), colour = colour)
        if (!open.fresh && changed == open.annotation) return
        scope.launch { store.save(changed.copy(updatedAt = System.currentTimeMillis())) }
    }

    fun delete() {
        val open = looking.value ?: return
        close()
        scope.launch { store.delete(open.annotation.id) }
    }

    private fun same(
        selection: Selection,
        also: (PageAnnotation) -> Boolean,
    ) = all.value.lastOrNull {
        it.version == version() && it.page == selection.page && it.boxes == selection.boxes && also(it)
    }

    private fun draft(
        selection: Selection,
        type: AnnotationType,
        colour: HighlightColour,
        now: Long,
    ) = PageAnnotation(
        newId(),
        documentId,
        version(),
        selection.page,
        type,
        colour,
        selection.boxes,
        selection.text,
        selection.before,
        selection.after,
        createdAt = now,
    )
}
