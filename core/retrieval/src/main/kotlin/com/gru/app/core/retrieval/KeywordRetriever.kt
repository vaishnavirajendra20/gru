package com.gru.app.core.retrieval

import com.gru.app.core.database.DocumentStore
import com.gru.app.core.model.SearchFilter
import com.gru.app.core.model.SearchHit

private const val DEFAULT_LIMIT = 8

// Question words would otherwise match almost every chunk.
private val STOPWORDS =
    (
        "a an and are as at be been but by can did do does for from had has have how i if in into is it its me my " +
            "of on or our so such that the their them then there these they this those to was we were what when " +
            "where which who whom why will with would you your explain tell say about between"
    ).split(' ').toSet()

private val WORD = Regex("""[\p{L}\p{N}]+""")
private val QUOTED = Regex("\"([^\"]*)\"")

/** Keyword search over the imported files (plan Part 2.12). */
class KeywordRetriever(
    private val store: DocumentStore,
) {
    suspend fun search(
        query: String,
        documentId: String? = null,
        limit: Int = DEFAULT_LIMIT,
        filter: SearchFilter = SearchFilter(),
    ): List<SearchHit> {
        val match = matchExpression(query) ?: return emptyList()
        return store.search(match, filter.within(documentId), limit)
    }

    companion object {
        /**
         * Turns typed text into an FTS5 expression. Text in double quotes must appear as that phrase; other words
         * are alternatives, so chunks with more of them rank higher. Every term is quoted, so nothing the student
         * types is read as FTS5 syntax. Returns null when there is nothing to search for.
         */
        fun matchExpression(query: String): String? {
            val phrases =
                QUOTED
                    .findAll(query)
                    .map { words(it.groupValues[1]) }
                    .filter { it.isNotEmpty() }
                    .toList()
            if (phrases.isNotEmpty()) return phrases.joinToString(" AND ") { "\"${it.joinToString(" ")}\"" }
            val all = words(query)
            val useful = all.filterNot { it in STOPWORDS }.ifEmpty { all }
            return useful.distinct().joinToString(" OR ") { "\"$it\"" }.ifEmpty { null }
        }

        private fun words(text: String) = WORD.findAll(text).map { it.value.lowercase() }.toList()
    }
}
