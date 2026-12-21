package com.example.localtutor.eval

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Fake component whose quality is controlled by the test: it returns the expected passage first or not. */
private class Fake(
    private val good: Boolean,
) : Evaluable {
    override val component = "fake"
    override val version = "1"
    override val versions = mapOf("model" to "none", "prompt" to "n/a")

    override fun supports(taskType: String) = taskType == "retrieval"

    override fun evaluate(record: JsonObject): JsonObject =
        buildJsonObject {
            val expected = record.strings("expectedPassageIds")
            put("ranked", stringArray(if (good) expected else listOf("nonsense")))
            put("abstained", JsonPrimitive(record.bool("mustAbstain")))
        }
}

class RunnerTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun makeDatasets(): File {
        val root = tmp.newFolder("datasets")
        val dir = File(root, "tiny/v1").apply { mkdirs() }
        val lines =
            (1..4).joinToString("\n") {
                """{"id":"q$it","question":"question $it","expectedPassageIds":["p$it"],"mustAbstain":false,"author":"test"}"""
            } + "\n" + """{"id":"q5","question":"unanswerable","expectedPassageIds":[],"mustAbstain":true,"author":"test"}""" + "\n"
        File(dir, "q.jsonl").writeText(lines)
        val entry = FileEntry("q.jsonl", Dataset.sha256(File(dir, "q.jsonl").readBytes()))
        val checksum = Dataset.checksumOf(listOf(entry))
        File(dir, "manifest.json").writeText(
            """{"name":"tiny","version":1,"description":"d","language":"en","licence":"CC0","taskType":"retrieval","schemaVersion":1,""" +
                """"author":"test","synthetic":true,"files":[{"path":"q.jsonl","sha256":"${entry.sha256}"}],"checksum":"$checksum"}""",
        )
        return root
    }

    @Test
    fun metricsAreComputedOnAKnownDataset() {
        val root = makeDatasets()
        val result = Runner(root).run(Dataset.load(root, "tiny/v1"), Fake(good = true))
        assertEquals(1.0, result.metrics.getValue("recall@5"), 1e-9)
        assertEquals(1.0, result.metrics.getValue("mrr"), 1e-9)
        assertEquals(1.0, result.metrics.getValue("abstention_accuracy"), 1e-9)
        val worse = Runner(root).run(Dataset.load(root, "tiny/v1"), Fake(good = false))
        assertEquals(0.0, worse.metrics.getValue("recall@5"), 1e-9)
    }

    @Test
    fun resultRecordsVersionsSeedAndSampleGuidance() {
        val root = makeDatasets()
        val json = Runner(root, seed = 7).run(Dataset.load(root, "tiny/v1"), Fake(true)).json.toString()
        listOf("\"seed\":7", "\"component\":\"fake\"", "\"versions\"", "\"model\":\"none\"", "\"checksum\"", "too small").forEach {
            assertTrue("missing $it in $json", json.contains(it))
        }
    }

    @Test
    fun reviewSampleIsReproducibleForAFixedSeed() {
        val root = makeDatasets()
        val ds = Dataset.load(root, "tiny/v1")
        val a = Runner(root, seed = 3).run(ds, Fake(true)).json["humanReviewSample"].toString()
        val b = Runner(root, seed = 3).run(ds, Fake(true)).json["humanReviewSample"].toString()
        assertEquals(a, b)
    }

    @Test
    fun injectedWorseResultFailsAgainstBaseline() {
        val root = makeDatasets()
        val out = File(tmp.root, "results").path
        val base = arrayOf("--dataset", "tiny/v1", "--component", "fake", "--datasets-dir", root.path, "--out", out)
        assertEquals(0, execute(base, listOf(Fake(true))))
        assertEquals(0, execute(base + "--accept-baseline", listOf(Fake(true))))
        assertEquals("same quality passes", 0, execute(base, listOf(Fake(true))))
        assertEquals("worse quality must fail", 1, execute(base, listOf(Fake(false))))
    }

    @Test
    fun compareHonoursDirectionAndTolerance() {
        val base = mapOf("recall@5" to 0.9, "latency_p50" to 10.0, "wer" to 0.1)
        assertTrue(Runner.compare(mapOf("recall@5" to 0.89, "latency_p50" to 10.0, "wer" to 0.1), base, 0.02).isEmpty())
        assertEquals(1, Runner.compare(mapOf("recall@5" to 0.8, "latency_p50" to 10.0, "wer" to 0.1), base, 0.02).size)
        assertEquals(1, Runner.compare(mapOf("recall@5" to 0.9, "latency_p50" to 10.0, "wer" to 0.3), base, 0.02).size)
        assertEquals(1, Runner.compare(mapOf("recall@5" to 0.9, "wer" to 0.1), base, 0.02).size)
    }

    @Test
    fun tamperedDatasetIsRejected() {
        val root = makeDatasets()
        File(root, "tiny/v1/q.jsonl").appendText("""{"id":"x","question":"q"}""" + "\n")
        try {
            Dataset.load(root, "tiny/v1")
            assertFalse("should have thrown", true)
        } catch (e: DatasetException) {
            assertTrue(e.message!!.contains("Checksum mismatch"))
        }
    }
}
