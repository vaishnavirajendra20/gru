package com.gru.app.core.teaching

import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.retrieval.GroundedResult

/** The level of help that is the whole solution. */
internal const val FULL = 6

private const val METHOD_ONLY = "Your files give the method, but it could not be worked out for these numbers. "
private const val CALCULATION_ONLY =
    "Only the calculated answer is given here. I have left out written working, because it could not be squared with that answer."

private fun bare(text: String) = text.lowercase().filter(Char::isLetterOrDigit)

/** Worked solutions, written by the model and held against calculation before they are shown (plan T6.7.4). */
internal class Solutions(
    private val answer: suspend (String, RetrievalScope) -> GroundedResult,
    private val calculator: Calculator,
    private val disagreed: () -> Unit,
) {
    /** The whole solution. Where the answer can be calculated, what is shown has been held against it. */
    suspend fun whole(
        context: ActionContext,
        problem: String,
    ): GroundedResult {
        val truth = calculator.calculate(problem)
        var solved = solve(context, problem)
        var agreement = truth?.let { agreement(problem, it, solved) }
        if (truth != null && agreement == Agreement.DISAGREES) {
            disagreed()
            // Asked once more, with the answer given.
            solved = solve(context, "$problem The answer is ${truth.answer}.")
            agreement = agreement(problem, truth, solved)
        }
        val words = (solved as? GroundedResult.Answered)?.takeIf { agreement != Agreement.DISAGREES }
        // A solution the files do not support is reported as such; it is not made up. Calculation needs no files.
        if (words == null && truth == null) return solved
        val text =
            when {
                words == null -> CALCULATION_ONLY

                // Words with no value in them are the method, and are not passed off as this problem worked out.
                truth == null && finalValue(problem, words.text) == null -> METHOD_ONLY + words.text

                else -> words.text
            }
        return GroundedResult.Guided(
            text,
            FULL,
            words?.citations.orEmpty(),
            HintLadder.similar(problem),
            checked = truth?.answer,
        )
    }

    private fun agreement(
        problem: String,
        truth: Calculation,
        solved: GroundedResult,
    ) = (solved as? GroundedResult.Answered)?.let { calculator.agreement(problem, truth.answer, it.text) }

    /** A solution to draw hints from, unless calculation says it is wrong. */
    suspend fun sound(
        context: ActionContext,
        problem: String,
    ): GroundedResult.Answered? {
        val solved = solve(context, problem) as? GroundedResult.Answered ?: return null
        val truth = calculator.calculate(problem) ?: return solved
        if (calculator.agreement(problem, truth.answer, solved.text) != Agreement.DISAGREES) return solved
        disagreed()
        return null
    }

    /** Words that only say the problem again are no solution. */
    suspend fun solve(
        context: ActionContext,
        problem: String,
    ): GroundedResult {
        val made = answer("Solve this step by step: $problem", context.scope)
        val restated = made is GroundedResult.Answered && bare(made.text) in bare(problem)
        return if (restated) GroundedResult.Unverified(made.passages) else made
    }
}
