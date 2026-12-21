package com.example.localtutor.eval

import org.junit.Assert.assertEquals
import org.junit.Test

class MetricsTest {
    private val eps = 1e-9

    @Test
    fun recallPrecisionAndRank() {
        val ranked = listOf("a", "b", "c", "d")
        val relevant = setOf("b", "d", "z")
        assertEquals(2.0 / 3, Metrics.recallAtK(ranked, relevant, 4), eps)
        assertEquals(1.0 / 3, Metrics.recallAtK(ranked, relevant, 2), eps)
        assertEquals(0.5, Metrics.precisionAtK(ranked, relevant, 4), eps)
        assertEquals(0.5, Metrics.reciprocalRank(ranked, relevant), eps)
        assertEquals(0.0, Metrics.reciprocalRank(listOf("x"), relevant), eps)
    }

    @Test
    fun ndcgPerfectAndImperfect() {
        assertEquals(1.0, Metrics.ndcgAtK(listOf("a", "b"), setOf("a", "b"), 2), eps)
        // relevant item at rank 2 only: dcg = 1/log2(3), ideal = 1
        assertEquals(1.0 / (Math.log(3.0) / Math.log(2.0)), Metrics.ndcgAtK(listOf("x", "a"), setOf("a"), 2), eps)
        assertEquals(0.0, Metrics.ndcgAtK(listOf("x"), emptySet(), 2), eps)
    }

    @Test
    fun matchMetrics() {
        assertEquals(1.0, Metrics.exactMatch("The  Answer!", "the answer"), eps)
        assertEquals(0.0, Metrics.exactMatch("a", "b"), eps)
        // predicted "x is 4" vs expected "x equals 4": common tokens x and 4 -> p = r = 2/3 -> f1 = 2/3
        assertEquals(2.0 / 3, Metrics.partialMatch("x is 4", "x equals 4"), eps)
        assertEquals(1.0, Metrics.rate(listOf(true, true)), eps)
        assertEquals(0.5, Metrics.rate(listOf(true, false)), eps)
    }

    @Test
    fun kappaKnownValues() {
        assertEquals(1.0, Metrics.cohenKappa(listOf("a", "b", "a"), listOf("a", "b", "a")), eps)
        // classic example: observed 0.7, expected 0.5 -> kappa 0.4
        val a = List(20) { if (it < 10) "y" else "n" }
        val b = List(20) { if (it < 7 || it in 10..12) "y" else "n" }
        val kappa = Metrics.cohenKappa(a, b)
        assertEquals(0.4, kappa, eps)
    }

    @Test
    fun errorRates() {
        assertEquals(0.25, Metrics.wer("the cat sat on", "the cat sat on a"), 0.06)
        assertEquals(1.0 / 3, Metrics.wer("a b d", "a b c"), eps)
        assertEquals(1.0 / 3, Metrics.cer("abd", "abc"), eps)
        assertEquals(0.0, Metrics.wer("", ""), eps)
    }

    @Test
    fun citationGroundednessAbstentionLatency() {
        assertEquals(0.5, Metrics.citationCorrectness(listOf("p1", "p9"), setOf("p1")), eps)
        assertEquals(0.0, Metrics.citationCorrectness(emptyList(), setOf("p1")), eps)
        val checker = Metrics.overlapChecker(0.7)
        val sources = listOf("water boils at one hundred degrees celsius at sea level")
        assertEquals(0.5, Metrics.groundedness("Water boils at one hundred degrees. The moon is made of cheese.", sources, checker), eps)
        assertEquals(0.75, Metrics.abstentionAccuracy(listOf(true, false, true, true), listOf(true, false, false, true)), eps)
        assertEquals(3.0, Metrics.percentile(listOf(5.0, 1.0, 3.0, 2.0, 4.0), 50.0), eps)
        assertEquals(5.0, Metrics.percentile(listOf(5.0, 1.0, 3.0, 2.0, 4.0), 99.0), eps)
    }

    @Test
    fun confidenceIntervalShrinksWithMoreSamples() {
        val small = Metrics.ci95(listOf(0.0, 1.0, 0.0, 1.0))
        val large = Metrics.ci95(List(100) { (it % 2).toDouble() })
        assertEquals(true, large < small)
        assertEquals(0.0, Metrics.ci95(listOf(1.0)), eps)
    }
}
