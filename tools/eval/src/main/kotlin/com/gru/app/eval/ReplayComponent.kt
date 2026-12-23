package com.gru.app.eval

import kotlinx.serialization.json.JsonObject
import java.io.File

/**
 * Scores what the app itself answered on a device (plan Part 3.10). `EvaluationSuiteTest` prints one prediction per
 * question and `tools/eval_full.py` collects them; the metrics and the baseline comparison are the harness's.
 */
class ReplayComponent(
    predictions: File,
) : Evaluable {
    override val component = "device-replay"
    override val version = "1"
    override val versions = mapOf("environment" to "EMULATOR-ONLY", "model" to "see versions.json", "prompt" to "see versions.json")

    private val byId =
        predictions
            .readLines()
            .filter { it.isNotBlank() }
            .map { Dataset.json.parseToJsonElement(it) as JsonObject }
            .associateBy { it.str("id") }

    override fun supports(taskType: String) = taskType == "retrieval" || taskType == "grounded-answer"

    override fun evaluate(record: JsonObject): JsonObject =
        requireNotNull(byId[record.str("id")]) { "no prediction for ${record.str("id")}" }
}
