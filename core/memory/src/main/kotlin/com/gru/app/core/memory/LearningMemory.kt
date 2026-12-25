package com.gru.app.core.memory

import com.gru.app.core.database.MemoryStore
import com.gru.app.core.model.Depth
import com.gru.app.core.model.MemoryCandidate
import com.gru.app.core.model.MemoryCategory
import com.gru.app.core.model.MemoryRecord
import com.gru.app.core.model.MisconceptionFinding
import com.gru.app.core.model.Provenance

private const val SEEN_CONFIDENCE = 0.9f
private const val PER_REPEAT = 0.05f
private const val MOST_LINES = 3

/** What a request is about, as far as memory needs to know it. */
enum class Need {
    /** A fact looked up: nothing about the student is used. */
    LOOK_UP,
    EXPLANATION,
    PROBLEM,

    /** Revising, exam questions and how to study. */
    PLANNING,
}

/** What is remembered that bears on one request (master plan 4.5): [lines] say it in words the student can read. */
data class Recall(
    val level: Depth? = null,
    /** True for "hints first", false for "answers straight away", null when nothing was said. */
    val hintsFirst: Boolean? = null,
    val repeatedMistake: Boolean = false,
    val lines: List<String> = emptyList(),
)

/** The one way memory is written and read (plan T5.9.2 and T5.9.4). No model output is written as it stands. */
class LearningMemory(
    private val store: MemoryStore,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /**
     * Keeps [candidate]: a new thing is added, the same thing said again is confirmed, and a different value replaces
     * the old one unless the old one comes from a stronger source.
     */
    suspend fun remember(candidate: MemoryCandidate) {
        val old = store.current().firstOrNull { sameThing(it.about, candidate) }
        val fresh = MemoryRecord(about = candidate, createdAt = now(), confirmedAt = now())
        when {
            old == null -> {
                store.add(fresh)
            }

            old.about.value == candidate.value -> {
                val surer = (old.about.confidence + PER_REPEAT).coerceAtMost(1f)
                val about = old.about.copy(confidence = surer, provenance = maxOf(old.about.provenance, candidate.provenance))
                store.update(old.copy(about = about, confirmedAt = now(), times = old.times + 1))
            }

            candidate.provenance >= old.about.provenance -> {
                store.replace(old, fresh)
            }
        }
    }

    /** A mistake that was shown by calculation. What the model alone thinks is wrong is not kept (plan T5.9.3). */
    suspend fun mistake(
        documentId: String,
        finding: MisconceptionFinding,
    ) {
        val kind =
            finding.type.name
                .lowercase()
                .replace('_', ' ')
        val candidate =
            MemoryCandidate(
                MemoryCategory.MISTAKE,
                kind,
                kind,
                Provenance.OBSERVED,
                SEEN_CONFIDENCE,
                "Checked by calculation in your working",
                documentId,
            )
        remember(candidate)
    }

    /** Only what bears on this kind of request, and on this file (master plan 4.7). */
    suspend fun recall(
        need: Need,
        documentId: String,
    ): Recall {
        if (need == Need.LOOK_UP) return Recall()
        val all = store.current().map { it.about to it.times }

        val preferences = all.filter { it.first.category == MemoryCategory.PREFERENCE }.associate { it.first.key to it.first.value }
        val depth = preferences[PreferenceExtractor.DEPTH]
        val hints = preferences[PreferenceExtractor.HINTS]?.takeIf { need == Need.PROBLEM }?.let { it == PreferenceExtractor.FIRST }
        val mistakes =
            all.filter {
                need == Need.PROBLEM && it.first.category == MemoryCategory.MISTAKE && it.first.documentId == documentId
            }
        val goals = all.filter { need == Need.PLANNING && it.first.category == MemoryCategory.GOAL }
        val lines =
            listOfNotNull(
                depth?.let { "you prefer $it explanations" },
                hints?.let { if (it) "you prefer hints first" else "you prefer answers straight away" },
                mistakes.firstOrNull()?.let { "you had a ${it.first.value} mistake in this file before, so check that step" },
            ) + goals.map { it.first.value }
        val level = depth?.let { if (it == PreferenceExtractor.SIMPLE) Depth.BEGINNER else Depth.ADVANCED }
        return Recall(level, hints, mistakes.any { it.second > 1 }, lines.take(MOST_LINES))
    }

    private fun sameThing(
        a: MemoryCandidate,
        b: MemoryCandidate,
    ) = a.category == b.category && a.key == b.key && a.documentId == b.documentId
}
