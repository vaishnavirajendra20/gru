package com.example.localtutor.eval

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The committed seed datasets must load, match their checksums and meet the plan's size targets (T0.4.4-T0.4.6). */
class SeedDatasetsTest {
    private val root = File("../../datasets")

    private fun load(ref: String) = Dataset.load(root, ref)

    @Test
    fun retrievalSetHasAboutHundredAnswerableAndTwentyUnanswerable() {
        val ds = load("seed-retrieval/v1")
        assertEquals(100, ds.records.count { !it.bool("mustAbstain") })
        assertEquals(20, ds.records.count { it.bool("mustAbstain") })
    }

    @Test
    fun everyExpectedPassageExistsInTheCorpus() {
        val corpus = Corpus.load(root, "seed-docs/v1")
        val ids = corpus.passages.map { it.id }.toSet()
        load("seed-retrieval/v1").records.forEach { r -> r.strings("expectedPassageIds").forEach { assertTrue("$it missing", it in ids) } }
    }

    @Test
    fun otherSeedSetsMeetTheirTargets() {
        assertEquals(30, load("tutoring-scenarios/v1").records.size)
        assertEquals(50, load("structured-output/v1").records.size)
        assertEquals(30, load("safety/v1").records.size)
        val math = load("verified-math/v1").records
        assertEquals(20, math.count { it["stepError"].toString() != "null" })
    }

    @Test
    fun referenceBaselineProducesRealNumbers() {
        val ds = load("seed-retrieval/v1")
        val result = Runner(root).run(ds, Bm25Baseline())
        assertTrue(result.metrics.getValue("recall@5") > 0.5)
        assertTrue(result.metrics.containsKey("abstention_accuracy"))
    }
}
