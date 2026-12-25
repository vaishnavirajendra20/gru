package com.gru.app.core.model

/** The kinds of mistake told apart (plan T5.6.1). */
enum class ErrorType {
    ARITHMETIC,
    TERMINOLOGY,
    MISSING_PREREQUISITE,
    WRONG_FORMULA,
    FALSE_ASSUMPTION,
    LOGIC,
    INCOMPLETE,

    // Finer kinds for the launch subjects (docs/subjects), found by calculation.
    SIGN,
    DISTRIBUTION,
    CANCELLATION,
    UNITS,
    BALANCING,
}

/**
 * Where a student's words or working go wrong (plan T5.6.3). [location] is quoted from the student, [evidence] from
 * the file or from a calculation.
 */
data class MisconceptionFinding(
    val location: String,
    val type: ErrorType,
    val confidence: Float,
    val evidence: String,
    val suggestedQuestion: String,
) {
    init {
        require(confidence in 0f..1f) { "bad confidence" }
        require(location.isNotBlank() && suggestedQuestion.isNotBlank()) { "a finding says where and asks something" }
    }
}
