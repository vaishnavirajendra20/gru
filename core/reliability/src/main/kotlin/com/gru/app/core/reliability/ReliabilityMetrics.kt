package com.gru.app.core.reliability

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

enum class Outcome { VALID, INVALID, RETRY, FALLBACK, ERROR, VERIFIED, VERIFICATION_FAILED, ABSTAINED }

/** Counts for one model and prompt version (plan section 3A.5). */
data class ReliabilityCounts(
    private val counts: Map<Outcome, Int> = emptyMap(),
) {
    operator fun get(outcome: Outcome): Int = counts[outcome] ?: 0

    fun add(outcome: Outcome) = ReliabilityCounts(counts + (outcome to this[outcome] + 1))

    /** Share of replies that matched their schema; null before any. */
    val schemaValidRate get() = rate(this[Outcome.VALID], this[Outcome.VALID] + this[Outcome.INVALID])

    /** Retries per structured request that reached an end. */
    val retryRate get() = rate(this[Outcome.RETRY], this[Outcome.VALID] + this[Outcome.FALLBACK])

    val verificationFailureRate
        get() = rate(this[Outcome.VERIFICATION_FAILED], this[Outcome.VERIFIED] + this[Outcome.VERIFICATION_FAILED])

    val abstentionRate get() = rate(this[Outcome.ABSTAINED], this[Outcome.VALID] + this[Outcome.FALLBACK])

    private fun rate(
        part: Int,
        whole: Int,
    ): Double? = if (whole == 0) null else part.toDouble() / whole
}

data class MetricKey(
    val modelId: String,
    val prompt: PromptRef,
)

/** Content-free counters, kept in memory and read by the evaluation harness. */
class ReliabilityMetrics {
    private val counts = MutableStateFlow(emptyMap<MetricKey, ReliabilityCounts>())

    fun record(
        key: MetricKey,
        outcome: Outcome,
    ) = counts.update { it + (key to (it[key] ?: ReliabilityCounts()).add(outcome)) }

    fun snapshot(): Map<MetricKey, ReliabilityCounts> = counts.value
}
