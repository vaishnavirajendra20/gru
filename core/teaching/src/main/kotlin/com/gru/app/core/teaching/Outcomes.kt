package com.gru.app.core.teaching

import com.gru.app.core.model.Depth
import com.gru.app.core.model.HelpMove
import com.gru.app.core.model.Observation
import com.gru.app.core.retrieval.GroundedResult

/** What one request and its result say about the strategies used (plan T5.8.4). */
internal fun observations(
    before: ActionContext,
    made: ActionContext,
    result: GroundedResult,
): List<Pair<String, Observation>> {
    val last = before.recent.lastOrNull()?.strategy
    val asked =
        when {
            last == null -> null
            before.request.help == HelpMove.CHECK -> last to tried(result)
            made.request.depth == Depth.BEGINNER && before.request.depth == null -> last to Observation.ASKED_SIMPLER
            made.request.depth == Depth.ADVANCED && before.request.depth == null -> last to Observation.ASKED_DEEPER
            else -> null
        }
    val used =
        when (result) {
            is GroundedResult.Answered -> result.strategy
            is GroundedResult.Guided -> result.strategy
            else -> null
        }
    return listOfNotNull(asked, used?.let { it to Observation.SHOWN })
}

private fun tried(result: GroundedResult) =
    if (result is GroundedResult.Guided && result.practice != null) Observation.SOLVED else Observation.NOT_YET
