package com.gru.app.core.model

/**
 * What to search within (plan T3.6.5); null means no limit, an empty set means nothing. A folder or a subject is a
 * set of [documents]. [chapter] is a section path as chunks carry it, and takes in the sections under it.
 */
data class SearchFilter(
    val documents: Set<String>? = null,
    val chapter: String? = null,
    val pages: IntRange? = null,
    val types: Set<ElementType>? = null,
) {
    /** The same, limited to one document when [documentId] is given. */
    fun within(documentId: String?): SearchFilter = if (documentId == null) this else copy(documents = setOf(documentId))
}
