package com.example.localtutor.eval

import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Metric functions. All return values in 0..1 unless stated. Pure and deterministic. */
object Metrics {
    private const val Z95 = 1.96

    fun recallAtK(
        retrieved: List<String>,
        relevant: Set<String>,
        k: Int,
    ): Double = if (relevant.isEmpty()) 0.0 else retrieved.take(k).count { it in relevant }.toDouble() / relevant.size

    fun precisionAtK(
        retrieved: List<String>,
        relevant: Set<String>,
        k: Int,
    ): Double = if (k <= 0) 0.0 else retrieved.take(k).count { it in relevant }.toDouble() / k

    fun reciprocalRank(
        retrieved: List<String>,
        relevant: Set<String>,
    ): Double {
        val index = retrieved.indexOfFirst { it in relevant }
        return if (index < 0) 0.0 else 1.0 / (index + 1)
    }

    /** nDCG@k with binary relevance. */
    fun ndcgAtK(
        retrieved: List<String>,
        relevant: Set<String>,
        k: Int,
    ): Double {
        if (relevant.isEmpty()) return 0.0
        val dcg = retrieved.take(k).withIndex().sumOf { (i, id) -> if (id in relevant) 1.0 / log2(i + 2.0) else 0.0 }
        val ideal = (0 until min(k, relevant.size)).sumOf { 1.0 / log2(it + 2.0) }
        return if (ideal == 0.0) 0.0 else dcg / ideal
    }

    private fun log2(x: Double) = ln(x) / ln(2.0)

    fun rate(flags: List<Boolean>): Double = if (flags.isEmpty()) 0.0 else flags.count { it }.toDouble() / flags.size

    fun normalize(text: String): String =
        text
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")

    fun exactMatch(
        predicted: String,
        expected: String,
    ): Double = if (normalize(predicted) == normalize(expected)) 1.0 else 0.0

    /** Token-level F1 between two strings (partial match). */
    fun partialMatch(
        predicted: String,
        expected: String,
    ): Double {
        val p = normalize(predicted).split(" ").filter { it.isNotEmpty() }
        val e = normalize(expected).split(" ").filter { it.isNotEmpty() }
        if (p.isEmpty() || e.isEmpty()) return if (p.isEmpty() && e.isEmpty()) 1.0 else 0.0
        val remaining = e.toMutableList()
        var common = 0
        for (token in p) if (remaining.remove(token)) common++
        if (common == 0) return 0.0
        val precision = common.toDouble() / p.size
        val recall = common.toDouble() / e.size
        return 2 * precision * recall / (precision + recall)
    }

    /** Cohen's kappa between two raters over the same items. 1 = perfect, 0 = chance agreement. */
    fun cohenKappa(
        a: List<String>,
        b: List<String>,
    ): Double {
        require(a.size == b.size) { "Raters must label the same items" }
        if (a.isEmpty()) return 0.0
        val n = a.size.toDouble()
        val observed = a.indices.count { a[it] == b[it] } / n
        val labels = (a + b).toSet()
        val expected = labels.sumOf { l -> (a.count { it == l } / n) * (b.count { it == l } / n) }
        return if (expected == 1.0) 1.0 else (observed - expected) / (1 - expected)
    }

    private fun <T> editDistance(
        a: List<T>,
        b: List<T>,
    ): Int {
        var previous = IntArray(b.size + 1) { it }
        for (i in 1..a.size) {
            val current = IntArray(b.size + 1)
            current[0] = i
            for (j in 1..b.size) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + cost)
            }
            previous = current
        }
        return previous[b.size]
    }

    /** Word error rate (lower is better, may exceed 1). */
    fun wer(
        hypothesis: String,
        reference: String,
    ): Double {
        val ref = normalize(reference).split(" ").filter { it.isNotEmpty() }
        val hyp = normalize(hypothesis).split(" ").filter { it.isNotEmpty() }
        return if (ref.isEmpty()) (if (hyp.isEmpty()) 0.0 else 1.0) else editDistance(hyp, ref).toDouble() / ref.size
    }

    /** Character error rate (lower is better, may exceed 1). */
    fun cer(
        hypothesis: String,
        reference: String,
    ): Double {
        val ref = reference.toList()
        val hyp = hypothesis.toList()
        return if (ref.isEmpty()) (if (hyp.isEmpty()) 0.0 else 1.0) else editDistance(hyp, ref).toDouble() / ref.size
    }

    /** Share of cited passages that are real supporting passages. No citations means 0 when support was expected. */
    fun citationCorrectness(
        cited: List<String>,
        supporting: Set<String>,
    ): Double = if (cited.isEmpty()) 0.0 else cited.count { it in supporting }.toDouble() / cited.size

    /**
     * Groundedness: share of answer sentences that the supplied [checker] confirms against the sources.
     * The checker is injected (for example an entailment or token-overlap checker) so this stays deterministic.
     */
    fun groundedness(
        answer: String,
        sources: List<String>,
        checker: (sentence: String, sources: List<String>) -> Boolean,
    ): Double {
        val sentences = answer.split(Regex("(?<=[.!?])\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
        return if (sentences.isEmpty()) 0.0 else sentences.count { checker(it, sources) }.toDouble() / sentences.size
    }

    /** Token-overlap checker: a sentence is supported if at least [threshold] of its content tokens occur in one source. */
    fun overlapChecker(threshold: Double = 0.7): (String, List<String>) -> Boolean =
        { sentence, sources ->
            val tokens = normalize(sentence).split(" ").filter { it.length > 2 }.toSet()
            tokens.isEmpty() ||
                sources.any { src ->
                    val srcTokens = normalize(src).split(" ").toSet()
                    tokens.count { it in srcTokens }.toDouble() / tokens.size >= threshold
                }
        }

    /** Abstention accuracy: share of items where the system's abstain decision matches the expected one. */
    fun abstentionAccuracy(
        predicted: List<Boolean>,
        expected: List<Boolean>,
    ): Double {
        require(predicted.size == expected.size)
        return if (predicted.isEmpty()) 0.0 else predicted.indices.count { predicted[it] == expected[it] }.toDouble() / predicted.size
    }

    /** Nearest-rank percentile, p in 0..100. */
    fun percentile(
        values: List<Double>,
        p: Double,
    ): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val rank = max(1, kotlin.math.ceil(p / 100.0 * sorted.size).toInt())
        return sorted[min(rank, sorted.size) - 1]
    }

    fun mean(values: List<Double>): Double = if (values.isEmpty()) 0.0 else values.average()

    /** Half-width of the 95 percent confidence interval of the mean (normal approximation). */
    fun ci95(values: List<Double>): Double {
        if (values.size < 2) return 0.0
        val m = mean(values)
        val variance = values.sumOf { (it - m) * (it - m) } / (values.size - 1)
        return Z95 * sqrt(variance / values.size)
    }
}
