package com.gru.app.core.teaching

import com.gru.app.core.model.HelpMove
import com.gru.app.core.model.StudentAttempt
import com.gru.app.core.retrieval.GroundedResult

private const val NUDGE_AFTER = 3
private const val REFLECT_EVERY = 3

private const val NUDGE =
    "Next time, have a go at the first step before looking: trying first helps it stick. The choice stays yours."
private const val REFLECT = "Before you move on: what was the key step? Say it in one sentence."

/**
 * The few things said about how the student is studying (plan T5.7.3 and T5.7.5): after several solutions asked for
 * without a try, a suggestion to try first; after some finished problems, a question to look back with. Neither ever
 * holds anything back, and neither counts days or streaks. Kept for as long as the app runs, not stored.
 */
class Coaching {
    private var untried = 0
    private var finished = 0

    fun after(
        before: StudentAttempt,
        move: HelpMove,
        result: GroundedResult,
    ): GroundedResult {
        if (result !is GroundedResult.Guided) return result
        val shown = move == HelpMove.SHOW && before.level == 0 && before.failed == 0
        if (move == HelpMove.CHECK) untried = 0
        if (shown && ++untried >= NUDGE_AFTER) {
            untried = 0
            return result.copy(text = "${result.text}\n\n$NUDGE")
        }
        // Only a finished right answer offers a similar problem without a solution having been shown.
        val solvedByStudent = move == HelpMove.CHECK && result.practice != null
        return if (solvedByStudent && ++finished % REFLECT_EVERY == 0) {
            result.copy(text = "${result.text}\n\n$REFLECT")
        } else {
            result
        }
    }
}
