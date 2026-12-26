package com.gru.app.core.model

/** Something the student is working towards. Only the student adds one (T10.2.2). Higher [priority] comes first. */
data class LearningGoal(
    val id: String,
    val title: String,
    /** The day of the exam, as milliseconds; null when there is none. */
    val examDate: Long?,
    val priority: Int,
    val createdAt: Long,
)

/** An idea found in the student's files. [id] is its name as compared, so that two files share it. */
data class StudyConcept(
    val id: String,
    val name: String,
    /** The file the student trusts most for what it means; null when not chosen. */
    val preferredDocumentId: String? = null,
)

/** The sentence of one file that says what a concept is, or mentions it. */
data class ConceptSource(
    val conceptId: String,
    val documentId: String,
    val page: Int,
    val quote: String,
    /** True when the sentence says what the concept is. */
    val defines: Boolean,
)

enum class LinkKind { PREREQUISITE, RELATED }

/** [from] leads to [to]: for a prerequisite, [from] is needed first. */
data class ConceptLink(
    val from: String,
    val to: String,
    val kind: LinkKind,
    val origin: Origin,
    val confidence: Float,
    val quote: String = "",
    val documentId: String? = null,
    /** The student said it is wrong; it is kept so that it does not come back. */
    val removed: Boolean = false,
)

/** What a piece of evidence came from, weakest first. */
enum class EvidenceSource { READ, ASKED, CARD, TUTOR, TEST }

/** One thing seen about one concept (T10.3.1). */
data class Evidence(
    val conceptId: String,
    val source: EvidenceSource,
    /** Says which reading, message, problem, card or answer, so that the same one is kept once. */
    val sourceId: String,
    val at: Long,
    /** Set when it belongs to a file and goes with it; a test's marking outlives its file. */
    val documentId: String? = null,
    val questionType: QuestionType? = null,
    val level: Level? = null,
    val helped: Boolean = false,
    /** How much of it was right, from 0 to 1; null when nothing was answered, only seen. */
    val share: Float? = null,
    /** How sure the marking or check was. */
    val confidence: Float = 1f,
    val mistakes: Set<MistakeKind> = emptySet(),
    /** The student removed it; it is kept so that it is not gathered again. */
    val removed: Boolean = false,
)

enum class RevisionKind { CONCEPT, CARD }

enum class RevisionStatus { ACTIVE, DISMISSED }

/** Something to come back to (T10.6.2). [front] is asked, [back] is the answer from the file or the marking key. */
data class RevisionItem(
    val id: String,
    val conceptId: String,
    val kind: RevisionKind,
    val front: String,
    val back: String,
    val documentId: String? = null,
    val due: Long,
    val intervalDays: Int = 0,
    /** Good recalls in a row. */
    val streak: Int = 0,
    val lapses: Int = 0,
    val status: RevisionStatus = RevisionStatus.ACTIVE,
    val reviewedAt: Long? = null,
)
