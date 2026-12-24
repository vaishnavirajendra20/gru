package com.gru.app.core.model

/** What a student can ask to have done with selected words (plan T4.5.1). */
enum class StudyAction { EXPLAIN, EXPAND, SHORTEN, ASK, TEST, VISUALIZE }

/**
 * One action on selected words (plan T4.5.2). [source] says which document and page they are on, [surrounding] is the
 * text around them on that page, and [section] is the heading they are under, if the document has headings.
 */
data class ActionRequest(
    val action: StudyAction,
    val source: SourceRef,
    val text: String,
    val surrounding: String,
    val section: String? = null,
    /** Chosen by the student once Part 5 offers teaching modes. */
    val teachingMode: String? = null,
    val language: String = "en",
    val preferences: Map<String, String> = emptyMap(),
)

/** Carries a request to whatever does it. Part 5.1 replaces the reader's stand-in, which uses its chat. */
fun interface ActionDispatcher {
    fun dispatch(request: ActionRequest)
}
