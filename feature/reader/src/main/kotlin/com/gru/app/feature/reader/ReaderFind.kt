package com.gru.app.feature.reader

import com.gru.app.core.ingestion.TextMatches
import com.gru.app.core.model.DocumentPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** One appearance of the searched words: the [nth] (from 0) on [page]. */
data class FindHit(
    val page: Int,
    val nth: Int,
)

data class FindState(
    val open: Boolean = false,
    val query: String = "",
    val hits: List<FindHit> = emptyList(),
    /** The place of the shown hit in [hits]. */
    val at: Int = 0,
)

/** Searching within the open document (plan T4.3.3). [show] marks a hit and scrolls to it. */
class ReaderFind(
    private val scope: CoroutineScope,
    private val pages: suspend () -> List<DocumentPage>,
    private val show: suspend (FindHit, String) -> Unit,
) {
    private val found = MutableStateFlow(FindState())
    val state: StateFlow<FindState> = found.asStateFlow()
    private var searching: Job? = null

    fun open() {
        found.value = found.value.copy(open = true)
    }

    fun close() {
        searching?.cancel()
        found.value = FindState()
    }

    /** Searches the whole document and shows the first hit on [from] or a later page. */
    fun search(
        query: String,
        from: Int,
    ) {
        searching?.cancel()
        found.value = FindState(open = true, query = query)
        searching =
            scope.launch {
                val hits =
                    pages().flatMap { page ->
                        List(TextMatches.count(page.text, query)) { FindHit(page.number, it) }
                    }
                val first = hits.indexOfFirst { it.page >= from }.coerceAtLeast(0)
                found.value = FindState(open = true, query = query, hits = hits, at = first)
                hits.getOrNull(first)?.let { show(it, query) }
            }
    }

    /** [by] is 1 for the next hit and -1 for the one before, going round at the ends. */
    fun step(by: Int) {
        val now = found.value
        if (now.hits.isEmpty()) return
        val at = (now.at + by).mod(now.hits.size)
        found.value = now.copy(at = at)
        searching?.cancel()
        searching = scope.launch { show(now.hits[at], now.query) }
    }
}
