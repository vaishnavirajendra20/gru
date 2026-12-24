package com.gru.app.core.model

/** Where a piece of evidence comes from (plan section 8.3); the model and the student must be able to tell. */
enum class EvidenceLabel { ORIGINAL, STUDENT_NOTE, AI_SUMMARY, INFERENCE }

/** The place in the student's files: [positions] are the chunks the text was taken from, in reading order. */
data class SourceRef(
    val documentId: String,
    val documentTitle: String,
    val page: Int,
    val positions: List<Int>,
    /** Where in the page's stored text a selected passage is; null for whole chunks or when it cannot be lined up. */
    val chars: IntRange? = null,
    /** Where the passage is printed, one box for each line. */
    val boxes: List<PageBox> = emptyList(),
)

data class ContextEvidence(
    val label: EvidenceLabel,
    val citationId: String,
    val text: String,
    val source: SourceRef,
    val score: Double,
)

/** Something remembered about the student; Stages 5 and 10 fill these. */
data class ContextMemory(
    val kind: String,
    val summary: String,
    val provenance: String,
    val confidence: Float,
)

/** Tokens: what the model holds, what is kept free for its answer, and what the request uses. */
data class ContextBudget(
    val contextWindow: Int,
    val reservedForAnswer: Int,
    val used: Int,
)

/** Everything a request to the model is built from (plan section 8.3). */
data class ContextPackage(
    val task: String,
    val evidence: List<ContextEvidence>,
    val budget: ContextBudget,
    val selection: String? = null,
    val memories: List<ContextMemory> = emptyList(),
    val sessionSummary: String? = null,
    val preferences: Map<String, String> = emptyMap(),
    val teachingMode: String? = null,
    val language: String = "en",
)
