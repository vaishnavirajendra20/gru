package com.gru.app.core.model

/** The work so far on one problem of one file (plan T5.5.1). */
data class StudentAttempt(
    val documentId: String,
    val problem: String,
    /** The highest help given, 0 to 6. */
    val level: Int = 0,
    val failed: Int = 0,
    val hints: List<String> = emptyList(),
    /** The full worked solution has been shown, or the student reached the answer. */
    val finished: Boolean = false,
    val updatedAt: Long = 0,
)
