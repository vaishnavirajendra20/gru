package com.gru.app.core.model

/** What a student can ask to have done with selected words (plan T4.5.1). */
enum class StudyAction { EXPLAIN, EXPAND, SHORTEN, ASK, TEST, VISUALIZE, PRACTICE_QUESTION, CHECK_WORK, SUMMARIZE }

/** What the student asks of a problem they are being helped with (plan T5.5.1). */
enum class HelpMove { NEXT, STUCK, SHOW, CHECK }

/** How deep an answer goes (teaching rule `levels`); chosen by the student or worked out from what they have done. */
enum class Depth { BEGINNER, INTERMEDIATE, ADVANCED, EXAM, REVISION }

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
    /** What the student typed; null when the action was chosen on [text] alone. */
    val question: String? = null,
    /** Set to have the same thing made again at another depth (plan T5.1.3). */
    val depth: Depth? = null,
    /** Set when [question] is a problem already being worked on. */
    val help: HelpMove? = null,
    /** What the student has tried, for [HelpMove.CHECK]. */
    val tried: String? = null,
)
