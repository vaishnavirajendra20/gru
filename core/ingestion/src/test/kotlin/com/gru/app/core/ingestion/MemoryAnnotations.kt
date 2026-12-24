package com.gru.app.core.ingestion

import com.gru.app.core.database.AnnotationStore
import com.gru.app.core.model.PageAnnotation
import com.gru.app.core.model.PageBox
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

internal class MemoryAnnotations : AnnotationStore {
    private val all = MutableStateFlow(emptyMap<String, PageAnnotation>())

    override fun annotations(documentId: String) = all.map { saved -> saved.values.filter { it.documentId == documentId } }

    override suspend fun of(documentId: String) = all.value.values.filter { it.documentId == documentId }

    override suspend fun save(annotation: PageAnnotation) {
        all.value += annotation.id to annotation
    }

    override suspend fun delete(id: String) {
        all.value -= id
    }
}

/** A page as it might be printed: each line of [text] one row down, each character one step across. */
internal fun printedChars(text: String): List<PageChar> =
    text.lines().flatMapIndexed { row, line ->
        val top = 0.1f + row * 0.05f
        line.mapIndexed { i, c ->
            val left = 0.05f + i * 0.01f
            PageChar(c.toString(), if (c == ' ') NO_BOX else PageBox(left, top, left + 0.01f, top + 0.02f))
        } + PageChar("\n", NO_BOX)
    }
