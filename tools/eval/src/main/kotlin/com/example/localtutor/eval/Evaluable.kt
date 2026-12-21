package com.example.localtutor.eval

import kotlinx.serialization.json.JsonObject

/**
 * A pipeline component under evaluation. The runner feeds it dataset records and expects a prediction object whose
 * shape depends on the task type (see [Scorers]). Keep implementations deterministic for a fixed seed.
 */
interface Evaluable {
    /** Stable identifier used in result file names and baselines. */
    val component: String

    /** Version of the component logic, bumped when behaviour changes. */
    val version: String

    /** Model, prompt and other versions recorded in every result file (use "none" when not applicable). */
    val versions: Map<String, String>

    fun supports(taskType: String): Boolean

    /** Called once before the first record; [corpus] is the passages dataset named by the manifest, if any. */
    fun prepare(
        dataset: Dataset,
        corpus: Corpus?,
    ) {
    }

    fun evaluate(record: JsonObject): JsonObject
}
