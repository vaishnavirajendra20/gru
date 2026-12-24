package com.gru.app.feature.reader

import com.gru.app.core.database.ChunkContext
import com.gru.app.core.ingestion.PageText
import com.gru.app.core.ingestion.TextMatches
import com.gru.app.core.model.PageBox
import com.gru.app.core.model.SearchFilter
import com.gru.app.core.model.SourceRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val PAGE_CHUNKS = 200

/** Selected words and where they are from. */
data class Selection(
    val text: String,
    val source: SourceRef,
    /** What is around the words, to find them again in a changed file. */
    val before: String = "",
    val after: String = "",
    /** More of the page on both sides, sent with a request about the words. */
    val surrounding: String = "",
) {
    val page: Int get() = source.page
    val boxes: List<PageBox> get() = source.boxes
}

/** What the open document says about itself. */
internal data class Selectable(
    val documentId: String,
    val title: String,
    val storedText: suspend (Int) -> String,
    val text: suspend (Int) -> PageText,
)

/** Long press picks a word, dragging on picks more; the result is an exact [SourceRef] (plan T4.3.2). */
class ReaderSelection internal constructor(
    private val scope: CoroutineScope,
    private val chunks: ChunkContext,
    private val document: () -> Selectable?,
) {
    private val selected = MutableStateFlow<Selection?>(null)
    val state: StateFlow<Selection?> = selected.asStateFlow()

    private val missing = MutableStateFlow(false)

    /** True after a long press on a page that has no text to select. */
    val noText: StateFlow<Boolean> = missing.asStateFlow()

    private var anchor: Int? = null
    private var working: Job? = null

    /** [x] and [y] are shares of the page. */
    fun start(
        page: Int,
        x: Float,
        y: Float,
    ) {
        clear()
        val open = document() ?: return
        working =
            scope.launch {
                val text = open.text(page)
                missing.value = text.isEmpty
                val at = text.indexAt(x, y) ?: return@launch
                anchor = at
                select(open, text, page, text.wordAt(at))
            }
    }

    fun extend(
        page: Int,
        x: Float,
        y: Float,
    ) {
        val open = document() ?: return
        val from = anchor ?: return
        working?.cancel()
        working =
            scope.launch {
                val text = open.text(page)
                val to = text.indexAt(x, y) ?: return@launch
                select(open, text, page, text.between(from, to))
            }
    }

    fun clear() {
        working?.cancel()
        anchor = null
        selected.value = null
        missing.value = false
    }

    private suspend fun select(
        open: Selectable,
        text: PageText,
        page: Int,
        range: IntRange,
    ) {
        val words = text.text(range)
        val boxes = text.boxes(range)
        if (words.isEmpty() || boxes.isEmpty()) return
        val filter = SearchFilter(documents = setOf(open.documentId), pages = page..page)
        val onPage = chunks.passages(filter, PAGE_CHUNKS).map { it.chunk }
        val holding = onPage.filter { TextMatches.locate(it.text, words) != null }
        val source =
            SourceRef(
                open.documentId,
                open.title,
                page,
                holding.ifEmpty { onPage }.map { it.position },
                TextMatches.locate(open.storedText(page), words, text.occurrence(range)),
                boxes,
            )
        selected.value = Selection(words, source, text.before(range), text.after(range), text.surrounding(range))
    }
}
