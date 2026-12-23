package com.gru.app.core.model

/** How a heading was found, most trustworthy first. */
enum class HeadingSource { OUTLINE, CONTENTS, INFERRED }

/**
 * One heading and the pages under it (plan T3.3.1). [id] is its place in the list; [parent] is an earlier id or null.
 * Page ranges of a child lie within its parent's; neighbours may share a page.
 */
data class DocumentSection(
    val id: Int,
    val parent: Int?,
    val level: Int,
    val title: String,
    val startPage: Int,
    val endPage: Int,
    val source: HeadingSource,
)

enum class ElementType { PARAGRAPH, LIST, TABLE, FIGURE_CAPTION, DEFINITION, CALLOUT, FORMULA, CODE }

/** A logical block of a page, in reading order; [section] is the id of the heading it falls under. */
data class DocumentElement(
    val page: Int,
    val type: ElementType,
    val text: String,
    val section: Int?,
)

enum class ConceptKind { DEFINITION, FORMULA, KEY_TERM }

data class Concept(
    val kind: ConceptKind,
    val term: String,
    val text: String,
    val page: Int,
)

/**
 * What was worked out about a document (plan Part 3.3). It is all derived from the stored pages and the original and
 * can be rebuilt. [producer] names what made it; [aiDerived] is true only when a model wrote any of it.
 */
data class DocumentStructure(
    val sections: List<DocumentSection> = emptyList(),
    val elements: List<DocumentElement> = emptyList(),
    val concepts: List<Concept> = emptyList(),
    val producer: String = "",
    val aiDerived: Boolean = false,
)
