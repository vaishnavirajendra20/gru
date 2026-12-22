package com.gru.app.core.reliability

import com.gru.app.core.model.UntrustedText

/** How much checking a result needs before it is used (plan section 3A.2). */
enum class Criticality {
    /** Memory writes, mastery, marks, citations, numeric answers: only as [Verified]. */
    A,

    /** Teaching choices, diagrams, questions: schema plus rules. */
    B,

    /** Prose: grounding check where it rests on a document. */
    C,
}

enum class CheckFailure { UNKNOWN_CITATION, QUOTE_NOT_FOUND, NOT_GROUNDED, INCONSISTENT }

fun interface VerificationPass<in T> {
    /** Null when the subject passes. */
    suspend fun check(subject: T): CheckFailure?
}

/**
 * A value that was checked or confirmed. Anything that stores a Tier A result takes this type, and only [verify] and
 * [confirmedByUser] can make one.
 */
class Verified<out T> private constructor(
    val value: T,
    val byUser: Boolean,
) {
    companion object {
        fun <T> confirmedByUser(value: T) = Verified(value, byUser = true)

        internal fun <T> checked(value: T) = Verified(value, byUser = false)
    }
}

sealed interface Checked<out T> {
    data class Passed<T>(
        val result: Verified<T>,
    ) : Checked<T>

    data class Rejected(
        val failure: CheckFailure,
    ) : Checked<Nothing>
}

/** Runs every pass in order and stops at the first failure; the caller then abstains or asks. */
suspend fun <T> verify(
    subject: T,
    passes: List<VerificationPass<T>>,
    metrics: ReliabilityMetrics,
    key: MetricKey,
): Checked<T> {
    require(passes.isNotEmpty()) { "nothing to verify with" }
    for (pass in passes) {
        val failure = pass.check(subject)
        if (failure != null) {
            metrics.record(key, Outcome.VERIFICATION_FAILED)
            return Checked.Rejected(failure)
        }
    }
    metrics.record(key, Outcome.VERIFIED)
    return Checked.Passed(Verified.checked(subject))
}

data class SourcePassage(
    val citationId: String,
    val text: UntrustedText,
)

data class Claim(
    val citationId: String,
    val quote: String? = null,
)

/** A model's answer with what it cites and what it was given. */
data class CitedAnswer(
    val text: String,
    val claims: List<Claim>,
    val sources: List<SourcePassage>,
)

/** Every cited id was supplied, and quoted text is in that source. */
val CitationCheck =
    VerificationPass<CitedAnswer> { answer ->
        val sources = answer.sources.associate { it.citationId to normalise(it.text.raw) }
        answer.claims.firstNotNullOfOrNull { claim ->
            val source = sources[claim.citationId]
            when {
                source == null -> CheckFailure.UNKNOWN_CITATION
                claim.quote != null && normalise(claim.quote) !in source -> CheckFailure.QUOTE_NOT_FOUND
                else -> null
            }
        }
    }

/**
 * DRAFT heuristic until the evaluated check of Part 2.14: at least half of the answer's longer words must occur in
 * the sources. It catches answers about something else, not subtle errors.
 */
val GroundednessCheck =
    VerificationPass<CitedAnswer> { answer ->
        val supplied = words(answer.sources.joinToString(" ") { it.text.raw }).toSet()
        val used = words(answer.text)
        val grounded = used.isNotEmpty() && used.count { it in supplied } * 2 >= used.size
        CheckFailure.NOT_GROUNDED.takeUnless { grounded }
    }

/** Two independent results, for example from a second prompt, must say the same thing. */
val ConsistencyCheck =
    VerificationPass<Pair<String, String>> { (first, second) ->
        CheckFailure.INCONSISTENT.takeUnless { normalise(first) == normalise(second) }
    }

private val SPACES = Regex("\\s+")
private val NOT_WORD = Regex("[^\\p{L}\\p{N}]+")
private const val SHORTEST_WORD = 4

private fun normalise(text: String): String =
    text
        .lowercase()
        .replace('’', '\'')
        .replace('“', '"')
        .replace('”', '"')
        .replace(SPACES, " ")
        .trim()
        .trimEnd('.')

private fun words(text: String): List<String> = text.lowercase().split(NOT_WORD).filter { it.length >= SHORTEST_WORD }
