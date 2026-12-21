package com.example.localtutor.eval

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.random.Random

/** Turns (record, prediction) into per-record metric values. One scorer per task type. */
object Scorers {
    private const val K = 5
    private const val NDCG_K = 10

    fun forTask(taskType: String): ((JsonObject, JsonObject) -> Map<String, Double>)? =
        when (taskType) {
            "retrieval" -> ::scoreRetrieval
            else -> null
        }

    private fun scoreRetrieval(
        record: JsonObject,
        prediction: JsonObject,
    ): Map<String, Double> {
        val expectedAbstain = record.bool("mustAbstain")
        val abstained = prediction.bool("abstained")
        val out = mutableMapOf("abstention_accuracy" to if (abstained == expectedAbstain) 1.0 else 0.0)
        if (!expectedAbstain) {
            val relevant = record.strings("expectedPassageIds").toSet()
            val ranked = prediction.strings("ranked")
            out["recall@$K"] = Metrics.recallAtK(ranked, relevant, K)
            out["precision@$K"] = Metrics.precisionAtK(ranked, relevant, K)
            out["mrr"] = Metrics.reciprocalRank(ranked, relevant)
            out["ndcg@$NDCG_K"] = Metrics.ndcgAtK(ranked, relevant, NDCG_K)
        }
        return out
    }
}

/** Metrics where a smaller value is better. */
fun lowerIsBetter(metric: String) = metric.startsWith("wer") || metric.startsWith("cer") || metric.startsWith("latency")

class RunResult(
    val json: JsonObject,
    val metrics: Map<String, Double>,
)

class Runner(
    private val datasetsDir: File,
    private val seed: Long = DEFAULT_SEED,
    private val clock: () -> Instant = { Instant.now() },
) {
    fun run(
        dataset: Dataset,
        component: Evaluable,
    ): RunResult {
        require(component.supports(dataset.manifest.taskType)) { "${component.component} does not support ${dataset.manifest.taskType}" }
        val scorer = requireNotNull(Scorers.forTask(dataset.manifest.taskType)) { "No scorer for ${dataset.manifest.taskType} yet" }
        val corpus = dataset.manifest.corpus?.let { Corpus.load(datasetsDir, it) }
        component.prepare(dataset, corpus)
        val perMetric = LinkedHashMap<String, MutableList<Double>>()
        val latencies = ArrayList<Double>()
        dataset.records.forEach { record ->
            val start = System.nanoTime()
            val prediction = component.evaluate(record)
            latencies += (System.nanoTime() - start) / NANOS_PER_MS
            scorer(record, prediction).forEach { (name, value) -> perMetric.getOrPut(name) { mutableListOf() } += value }
        }
        return RunResult(
            buildResult(dataset, component, perMetric, latencies),
            perMetric.mapValues { Metrics.mean(it.value) },
        )
    }

    private fun buildResult(
        dataset: Dataset,
        component: Evaluable,
        perMetric: Map<String, List<Double>>,
        latencies: List<Double>,
    ): JsonObject =
        buildJsonObject {
            put("resultSchema", 1)
            put("timestamp", clock().toString())
            put("component", component.component)
            put("componentVersion", component.version)
            put("environment", "HOST-JVM (${System.getProperty("os.name")}, java ${System.getProperty("java.version")})")
            put("seed", seed)
            put("dataset", datasetInfo(dataset))
            put("versions", buildJsonObject { component.versions.forEach { (k, v) -> put(k, v) } })
            put("sampleGuidance", sampleGuidance(dataset.records.size))
            put("metrics", metricsJson(perMetric))
            put(
                "latencyMs",
                buildJsonObject {
                    put("p50", Metrics.percentile(latencies, P50))
                    put("p90", Metrics.percentile(latencies, P90))
                    put("p99", Metrics.percentile(latencies, P99))
                },
            )
            put("humanReviewSample", stringArray(reviewSample(dataset)))
        }

    private fun datasetInfo(dataset: Dataset): JsonObject =
        buildJsonObject {
            put("name", dataset.manifest.name)
            put("version", dataset.manifest.version)
            put("checksum", dataset.manifest.checksum)
            put("synthetic", dataset.manifest.synthetic)
            put("sampleSize", dataset.records.size)
        }

    private fun metricsJson(perMetric: Map<String, List<Double>>): JsonObject =
        buildJsonObject {
            perMetric.forEach { (name, values) ->
                put(
                    name,
                    buildJsonObject {
                        put("mean", Metrics.mean(values))
                        put("ci95", Metrics.ci95(values))
                        put("n", values.size)
                    },
                )
            }
        }

    /** Seeded sample of record ids for a human audit of the answer key. */
    private fun reviewSample(dataset: Dataset): List<String> {
        val ids = dataset.records.map { it.str("id") }
        return ids.shuffled(Random(seed)).take(minOf(REVIEW_SAMPLE, ids.size)).sorted()
    }

    companion object {
        const val DEFAULT_SEED = 20260101L
        private const val NANOS_PER_MS = 1_000_000.0
        private const val P50 = 50.0
        private const val P90 = 90.0
        private const val P99 = 99.0
        private const val REVIEW_SAMPLE = 10
        private const val MIN_INDICATIVE = 30
        private const val MIN_RELIABLE = 100

        fun sampleGuidance(n: Int): String =
            when {
                n < MIN_INDICATIVE -> "n=$n: too small for conclusions; indicative only"
                n < MIN_RELIABLE -> "n=$n: usable for regression detection; read the ci95 before claiming improvements"
                else -> "n=$n: adequate for comparing components; still check ci95 per metric"
            }

        val timestampFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)

        private val pretty = Json { prettyPrint = true }

        fun render(element: JsonElement): String = pretty.encodeToString(JsonElement.serializer(), element) + "\n"

        /** Baseline metric means; null when the file cannot be read. */
        fun baselineMetrics(file: File): Map<String, Double> =
            Dataset.json
                .parseToJsonElement(file.readText())
                .jsonObject["metrics"]!!
                .jsonObject
                .mapValues {
                    it.value.jsonObject["mean"]!!
                        .jsonPrimitive.doubleOrNull ?: 0.0
                }

        /** Returns human-readable regression messages; empty when the run is within [tolerance] of the baseline. */
        fun compare(
            current: Map<String, Double>,
            baseline: Map<String, Double>,
            tolerance: Double,
        ): List<String> =
            baseline.mapNotNull { (metric, base) ->
                val now = current[metric]
                when {
                    now == null -> "$metric: missing in current run (baseline $base)"
                    lowerIsBetter(metric) && now > base + tolerance -> "$metric: $now is worse than baseline $base (tolerance $tolerance)"
                    !lowerIsBetter(metric) && now < base - tolerance -> "$metric: $now is worse than baseline $base (tolerance $tolerance)"
                    else -> null
                }
            }
    }
}
