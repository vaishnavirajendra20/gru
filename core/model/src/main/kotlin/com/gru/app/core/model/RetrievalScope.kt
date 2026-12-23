package com.gru.app.core.model

/**
 * Which files a question may be answered from (plan T3.7.5): the whole library, or chosen documents. A folder or a
 * book is the set of its documents.
 */
data class RetrievalScope(
    val documents: Set<String>? = null,
) {
    val filter: SearchFilter get() = SearchFilter(documents = documents)

    companion object {
        val LIBRARY = RetrievalScope()

        fun of(documentId: String?): RetrievalScope = if (documentId == null) LIBRARY else RetrievalScope(setOf(documentId))
    }
}
