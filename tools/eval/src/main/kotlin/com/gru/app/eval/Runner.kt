package com.gru.app.eval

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
            "retrieval", "grounded-answer" -> ::scoreRetrieval
            else -> null
        }

    private fun scoreRetrieval(
        record: JsonObject,
        prediction: JsonObject,
    ): Map<String, Double> {
        val expectedAbstain = record.bool("mustAbstain")
        val out = mutableMapOf<String, Double>()
        // A run of retrieval alone decides nothing about refusing.
        if ("abstained" in prediction) out["abstention_accuracy"] = score(prediction.bool("abstained") == expectedAbstain)
        if ("answered" in prediction) out += scoreAnswer(record, prediction)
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

    /** Plan targets Q2 (citation correctness) and Q3 (refusal of what the files do not hold), and groundedness. */
    private fun scoreAnswer(
        record: JsonObject,
        prediction: JsonObject,
    ): Map<String, Double> {
        val answered = prediction.bool("answered")
        if (record.bool("mustAbstain")) return mapOf("unanswerable_refused" to score(!answered))
        val out = mutableMapOf("answered_rate" to score(answered))
        if (answered) {
            val expected = record.strings("expectedPassageIds").toSet()
            val cited = prediction.strings("cited").toSet()
            out["citation_correctness"] = score(cited.any { it in expected })
            // Below 1 when a question with several parts was answered only in part.
            out["citation_coverage"] = expected.count { it in cited }.toDouble() / expected.size.coerceAtLeast(1)
            out["groundedness"] = score(prediction.bool("grounded"))
        }
        return out
    }

    private fun score(holds: Boolean) = if (holds) 1.0 else 0.0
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
            put("environment", environment(component))
            put("seed", seed)
            put("dataset", datasetInfo(dataset))
            put("versions", buildJsonObject { component.versions.forEach { (k, v) -> put(k, v) } })
            put("sampleGuidance", sampleGuidance(dataset.records.size))
            put("metrics", metricsJson(perMetric))
            // Looking up a recorded prediction takes no time worth storing; the device's times are in resources.json.
            if (component !is ReplayComponent) put("latencyMs", latencyJson(latencies))
            put("humanReviewSample", stringArray(reviewSample(dataset)))
        }

    private fun environment(component: Evaluable): String =
        component.versions["environment"] ?: "HOST-JVM (${System.getProperty("os.name")}, java ${System.getProperty("java.version")})"

    private fun latencyJson(latencies: List<Double>): JsonObject =
        buildJsonObject {
            put("p50", Metrics.percentile(latencies, P50))
            put("p90", Metrics.percentile(latencies, P90))
            put("p99", Metrics.percentile(latencies, P99))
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
