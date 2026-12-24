package com.gru.app.core.retrieval

import com.gru.app.core.database.ChunkContext
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.model.ElementType
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.model.SearchHit

/** Passages offered for an answer found by searching. */
private const val SEARCH_PASSAGES = 4

/** A page or a whole document needs more of them; chunks are at most 64 tokens (D-039). */
private const val STRUCTURE_PASSAGES = 8

/** With several files in scope, no one of them takes more than this many places before the others are heard. */
private const val PER_DOCUMENT = 2

private const val CANDIDATES = 12

// "What is on page 2" and "summarise this" share no words with the passages, and the model then said they were not
// there. Asked these instead it answered more often (D-042). DRAFT, from three seed documents.
private const val ASK_PAGE = "What do the sources say? Answer in two or three sentences."
private const val ASK_OVERVIEW = "Explain what the sources teach, in your own words, and cite them."

// Enough chunks to see every section of a long chapter.
private const val OVERVIEW_CHUNKS = 2000

/** What was found for a question, or why nothing was looked for. */
data class Retrieval(
    val route: Route,
    val hits: List<SearchHit> = emptyList(),
    /** For [Route.COUNT]. */
    val counting: Counting? = null,
    val count: Int = 0,
    /** What the model is asked in place of the student's words, when those do not say what to look for. */
    val ask: String? = null,
)

/** Looks for each kind of question where its answer is (plan Part 3.7). */
class RoutedRetriever(
    private val hybrid: HybridRetriever,
    private val keyword: KeywordRetriever,
    private val chunks: ChunkContext,
    private val documents: DocumentStore,
) {
    suspend fun retrieve(
        question: String,
        scope: RetrievalScope = RetrievalScope.LIBRARY,
    ): Retrieval {
        val routed = QueryRouter.route(question)
        val one = scope.documents?.size == 1
        return when (routed.route) {
            Route.HISTORY -> Retrieval(routed.route)

            Route.COUNT -> count(routed, scope)

            // A page number or "this document" means something only when one document is meant.
            Route.PAGE -> if (one) page(routed, scope) else concept(question, scope)

            Route.OVERVIEW -> if (one) overview(scope) else concept(question, scope)

            Route.CONCEPT -> Retrieval(routed.route, spread(search(question, scope), scope).take(SEARCH_PASSAGES))

            Route.EXACT -> Retrieval(routed.route, first(exact(routed.queries.single(), scope), question, scope))

            Route.DEFINITION -> Retrieval(routed.route, first(definitions(routed.queries.single(), scope), question, scope))

            Route.COMPARISON -> Retrieval(routed.route, each(routed.queries, question, scope))

            // Searching the parts one by one found nothing more than one search did, so it is not done (D-042).
            Route.MULTI_PART -> Retrieval(routed.route, spread(search(question, scope), scope).take(SEARCH_PASSAGES))
        }
    }

    private suspend fun search(
        query: String,
        scope: RetrievalScope,
    ) = hybrid.search(query, limit = CANDIDATES, filter = scope.filter)

    /**
     * A search for [question] with no routing, for a question about words the student picked: a quoted phrase or a
     * page number inside those words must not decide where to look.
     */
    suspend fun concept(
        question: String,
        scope: RetrievalScope,
    ): Retrieval = Retrieval(Route.CONCEPT, spread(search(question, scope), scope).take(SEARCH_PASSAGES))

    private suspend fun exact(
        query: String,
        scope: RetrievalScope,
    ) = keyword.search(query, limit = CANDIDATES, filter = scope.filter)

    /** Passages that hold the term, those cut from a definition first. */
    private suspend fun definitions(
        term: String,
        scope: RetrievalScope,
    ) = exact(term, scope).sortedByDescending { it.chunk.type == ElementType.DEFINITION }

    /** The best of [found], then what an ordinary search adds. */
    private suspend fun first(
        found: List<SearchHit>,
        question: String,
        scope: RetrievalScope,
    ): List<SearchHit> {
        val best = spread(found, scope).take(SEARCH_PASSAGES / 2)
        return interleave(listOf(best + (search(question, scope) - best.toSet()))).take(SEARCH_PASSAGES)
    }

    /** Takes turns between the lists, so that every side of a question is among the passages. */
    private suspend fun each(
        queries: List<String>,
        question: String,
        scope: RetrievalScope,
    ): List<SearchHit> {
        val found = queries.map { spread(search(it, scope), scope) }
        return interleave(found + listOf(spread(search(question, scope), scope))).take(SEARCH_PASSAGES)
    }

    private suspend fun page(
        routed: Routed,
        scope: RetrievalScope,
    ): Retrieval {
        val page = checkNotNull(routed.page)
        val passages = chunks.passages(scope.filter.copy(pages = page..page), STRUCTURE_PASSAGES)
        return Retrieval(Route.PAGE, passages, ask = ASK_PAGE)
    }

    /** The first chunk of each section, evenly picked when there are more sections than places. */
    private suspend fun overview(scope: RetrievalScope): Retrieval {
        val all = chunks.passages(scope.filter, OVERVIEW_CHUNKS)
        val starts = all.distinctBy { it.chunk.sectionPath }
        // A document without headings has one section; then pick across its chunks.
        val from = if (starts.size >= STRUCTURE_PASSAGES) starts else all
        val picked = List(minOf(STRUCTURE_PASSAGES, from.size)) { from[it * from.size / minOf(STRUCTURE_PASSAGES, from.size)] }
        return Retrieval(Route.OVERVIEW, picked, ask = ASK_OVERVIEW)
    }

    private suspend fun count(
        routed: Routed,
        scope: RetrievalScope,
    ): Retrieval {
        val all = documents.documents()
        val counted =
            if (routed.counting == Counting.PAGES) {
                all.filter { scope.documents?.contains(it.id) != false }.sumOf { it.pageCount }
            } else {
                all.size
            }
        return Retrieval(Route.COUNT, counting = routed.counting, count = counted)
    }

    private fun spread(
        hits: List<SearchHit>,
        scope: RetrievalScope,
    ): List<SearchHit> = if (scope.documents?.size == 1) hits else diverse(hits, PER_DOCUMENT)

    companion object {
        /** Keeps the order, but moves a document's hits beyond its [perDocument] best behind the others. */
        fun diverse(
            hits: List<SearchHit>,
            perDocument: Int,
        ): List<SearchHit> {
            val kept =
                hits
                    .groupBy { it.chunk.documentId }
                    .values
                    .flatMap { it.take(perDocument) }
                    .toSet()
            return hits.filter { it in kept } + hits.filterNot { it in kept }
        }

        private fun interleave(lists: List<List<SearchHit>>): List<SearchHit> =
            (0 until (lists.maxOfOrNull { it.size } ?: 0))
                .flatMap { place -> lists.mapNotNull { it.getOrNull(place) } }
                .distinctBy { it.chunk.documentId to it.chunk.position }
    }
}
