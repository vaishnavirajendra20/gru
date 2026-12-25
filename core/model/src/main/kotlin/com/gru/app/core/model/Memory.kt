package com.gru.app.core.model

/** What kind of thing is remembered about the student (master plan 4.1). */
enum class MemoryCategory { PREFERENCE, GOAL, MISTAKE }

/** How it is known, weakest first: a weaker source never replaces what a stronger one said. */
enum class Provenance { INFERRED, OBSERVED, EXPLICIT }

/** Something that may be worth remembering. [key] says what it is about, so that the same thing is kept once. */
data class MemoryCandidate(
    val category: MemoryCategory,
    val key: String,
    val value: String,
    val provenance: Provenance,
    val confidence: Float,
    /** What it came from, in words the student can read. */
    val source: String,
    /** Set when it belongs to one file; removing the file removes it. */
    val documentId: String? = null,
)

/** A remembered thing with its history (plan T5.9.1). */
data class MemoryRecord(
    val id: Long = 0,
    val about: MemoryCandidate,
    val createdAt: Long,
    val confirmedAt: Long,
    /** How often it has been said or seen. */
    val times: Int = 1,
    /** The record that replaced this one; null while it is current. */
    val supersededBy: Long? = null,
)
