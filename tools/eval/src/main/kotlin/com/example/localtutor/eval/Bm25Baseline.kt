package com.example.localtutor.eval

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.math.ln

/**
 * Reference lexical retriever (BM25) used as the Stage 0 baseline. It is a stand-in so the harness has something real
 * to measure; it is NOT the product retrieval pipeline. Abstains when the best passage covers too few question terms.
 */
class Bm25Baseline(
    private val minCoverage: Double = DEFAULT_MIN_COVERAGE,
    private val k1: Double = 1.5,
    private val b: Double = 0.75,
) : Evaluable {
    override val component = "bm25-baseline"
    override val version = "1"
    override val versions = mapOf("model" to "none (lexical)", "prompt" to "n/a", "minCoverage" to minCoverage.toString())

    private var passages: List<Passage> = emptyList()
    private var tokens: List<List<String>> = emptyList()
    private var df: Map<String, Int> = emptyMap()
    private var avgLen = 1.0

    override fun supports(taskType: String) = taskType == "retrieval"

    override fun prepare(
        dataset: Dataset,
        corpus: Corpus?,
    ) {
        passages = requireNotNull(corpus) { "retrieval needs a corpus" }.passages
        tokens = passages.map { tokenize(it.title + " " + it.text) }
        df = tokens.flatMap { it.toSet() }.groupingBy { it }.eachCount()
        avgLen = tokens.map { it.size }.average().coerceAtLeast(1.0)
    }

    override fun evaluate(record: JsonObject): JsonObject {
        val query = tokenize(record.str("question")).filter { it !in STOPWORDS }.distinct()
        val scored =
            passages.indices
                .map { i -> i to score(query, tokens[i]) }
                .filter { it.second > 0.0 }
                .sortedWith(compareByDescending<Pair<Int, Double>> { it.second }.thenBy { passages[it.first].id })
        val top = scored.firstOrNull()?.first
        val coverage = if (top == null || query.isEmpty()) 0.0 else query.count { it in tokens[top] }.toDouble() / query.size
        return buildJsonObject {
            put("ranked", stringArray(scored.take(TOP_N).map { passages[it.first].id }))
            put("abstained", JsonPrimitive(coverage < minCoverage))
            put("coverage", JsonPrimitive(coverage))
        }
    }

    private fun score(
        query: List<String>,
        doc: List<String>,
    ): Double {
        val n = passages.size
        return query.sumOf { term ->
            val tf = doc.count { it == term }
            if (tf == 0) {
                0.0
            } else {
                val idf = ln(1 + (n - (df[term] ?: 0) + 0.5) / ((df[term] ?: 0) + 0.5))
                idf * tf * (k1 + 1) / (tf + k1 * (1 - b + b * doc.size / avgLen))
            }
        }
    }

    companion object {
        const val DEFAULT_MIN_COVERAGE = 0.5
        private const val TOP_N = 10
        private val STOPWORDS =
            setOf(
                "the",
                "a",
                "an",
                "is",
                "are",
                "was",
                "were",
                "of",
                "in",
                "on",
                "at",
                "to",
                "for",
                "and",
                "or",
                "what",
                "which",
                "who",
                "how",
                "why",
                "when",
                "does",
                "do",
                "did",
                "it",
                "its",
                "that",
                "this",
                "with",
                "by",
                "as",
                "be",
                "from",
                "can",
                "will",
                "than",
                "has",
                "have",
                "into",
                "about",
                "per",
                "one",
                "two",
            )

        fun tokenize(text: String): List<String> = Metrics.normalize(text).split(" ").filter { it.isNotEmpty() }
    }
}

fun defaultComponents(): List<Evaluable> = listOf(Bm25Baseline())
