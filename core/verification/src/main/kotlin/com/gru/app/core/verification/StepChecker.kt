package com.gru.app.core.verification

import com.gru.app.core.model.ErrorType

private const val HOLE = "holez"

/** What checking a student's working found (plan T6.4). */
sealed interface StepReport {
    /** No wrong line; [complete] when the working also reaches the whole answer. */
    data class Right(
        val complete: Boolean,
        val checked: Int,
    ) : StepReport

    /** [index] is the first wrong line, counted from 0. */
    data class Wrong(
        val index: Int,
        val line: String,
        val type: ErrorType,
        val why: String,
    ) : StepReport

    /** The line cannot be judged; [ask] is the question to put to the student. */
    data class Unclear(
        val index: Int,
        val ask: String,
    ) : StepReport
}

/** What one line came to. [reached] is true when it states the answer. */
internal sealed interface Judged {
    data class Fine(
        val reached: Boolean = false,
    ) : Judged

    /** Makes no claim that can be checked, such as "common denominator 54". */
    data object Skip : Judged

    data class Bad(
        val type: ErrorType,
        val why: String,
    ) : Judged

    data class Ask(
        val question: String,
    ) : Judged
}

/** A problem that working can be held against; it keeps what the lines so far have shown. */
internal interface Task {
    fun judge(line: String): Judged

    /** At the end: the line that lost part of the answer, if any, with what went wrong. */
    fun lost(): Pair<Int, Judged.Bad>? = null

    fun seen(index: Int) = Unit

    val complete: Boolean
}

/**
 * Checks typed working line by line by calculation: equations in one unknown, rearranged formulas, expressions,
 * derivatives and integrals of polynomials. A method it has not seen is accepted as long as each line holds.
 */
class StepChecker {
    /** Null when the problem itself is not one that can be checked. */
    fun check(
        problem: String,
        steps: List<String>,
    ): StepReport? = task(problem)?.let { walk(it, steps) }

    private fun walk(
        task: Task,
        steps: List<String>,
    ): StepReport? {
        var checked = 0
        var stopped: StepReport? = null
        var index = 0
        while (stopped == null && index < steps.size) {
            task.seen(index)
            when (val judged = judged(task, steps[index])) {
                is Judged.Bad -> stopped = StepReport.Wrong(index, steps[index], judged.type, judged.why)
                is Judged.Ask -> stopped = StepReport.Unclear(index, judged.question)
                is Judged.Fine -> checked++
                Judged.Skip -> Unit
            }
            index++
        }
        val lost = task.lost()?.let { (at, bad) -> StepReport.Wrong(at, steps[at], bad.type, bad.why) }
        return stopped ?: lost ?: StepReport.Right(task.complete, checked).takeIf { checked > 0 }
    }

    private fun judged(
        task: Task,
        line: String,
    ): Judged =
        try {
            if (line.isBlank()) Judged.Skip else task.judge(line)
        } catch (e: MathError) {
            Judged.Ask("I could not check this line (${e.message}). Can you write it another way?")
        }

    private fun task(problem: String): Task? {
        val request = MathExtractor.find(problem) ?: return null
        val args = request.args
        return try {
            when (request.tool) {
                ToolName.SOLVE -> equationTask(args.getValue("equation"), args["unknown"])
                ToolName.DIFFERENTIATE -> DerivativeTask(Parser.parse(args.getValue("expression")).expr, args["variable"] ?: "x")
                ToolName.INTEGRATE -> IntegralTask(args)
                ToolName.EVALUATE, ToolName.SIMPLIFY -> ExpressionTask(Parser.parse(args.getValue("expression")).expr)
                ToolName.BALANCE -> reaction(args.getValue("reaction"))?.let(::BalanceTask)
                ToolName.COMPARE, ToolName.LIMIT, ToolName.MOLAR_MASS, ToolName.CONVERT -> null
            }
        } catch (_: MathError) {
            null
        }
    }

    private fun equationTask(
        written: String,
        unknown: String?,
    ): Task? {
        val claim = sides(written).first.takeIf { ';' !in written && it.size == 2 }?.let { Claim(it[0], it[1]) } ?: return null
        val name = claim.letters.singleOrNull()
        return when {
            claim.letters.size > 1 -> FormulaTask(claim, unknown)
            name != null -> oneUnknown(claim, name)
            else -> null
        }
    }

    private fun oneUnknown(
        claim: Claim,
        name: String,
    ): Task? {
        val roots = Fraction.of(claim.difference)?.let { Solver.solve(it, name) }?.takeIf { !it.all } ?: return null
        return EquationTask(claim, name, roots.roots.map { it.value })
    }
}

/** The slip, for a claim about [letters] that does not hold; [right] says whether a claim would have. */
internal fun explain(
    before: List<Claim>,
    wrong: Claim,
    right: (Claim) -> Boolean,
    mended: (Claim) -> Boolean,
): Judged.Bad {
    val type = classify(before, wrong, right) { claim -> holed(claim, HOLE).any(mended) }
    val why =
        when (type) {
            ErrorType.SIGN -> "A sign has changed on this line."
            ErrorType.DISTRIBUTION -> "The whole bracket has to be multiplied or raised, not one term of it."
            ErrorType.CANCELLATION -> "Only a factor of the whole top and bottom can be cancelled."
            ErrorType.ARITHMETIC -> "A number on this line is not what the line before gives."
            else -> "This line does not follow from the one before."
        }
    return Judged.Bad(type, why)
}

internal fun unknownHole() = HOLE
