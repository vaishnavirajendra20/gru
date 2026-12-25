package com.gru.app.core.teaching

import com.gru.app.core.model.Latex
import com.gru.app.core.verification.StepChecker
import com.gru.app.core.verification.StepReport
import com.gru.app.core.verification.ToolName
import com.gru.app.core.verification.ToolRequest
import com.gru.app.core.verification.ToolRunner
import com.gru.app.core.verification.isMaths
import com.gru.app.core.verification.reaction
import com.gru.app.core.verification.uneven

private val SENTENCE = Regex("""[\n;:]|[.!?](?=\s|$)|,(?=\s)|\b(?:so|then|gives|giving|therefore|hence|means|get|gets)\b""")
private val EQUALS_APART = Regex("""\s*=\s*""")
private val ARROW = Regex("""->|→|⇌""")
private const val SPECIES = """(?:\d+\s*)?(?:[A-Z][a-z]?\d*|\((?:[A-Z][a-z]?\d*)+\)\d*)+"""
private val REACTION = Regex("""$SPECIES(?:\s*\+\s*$SPECIES)*\s*(?:->|→|⇌)\s*$SPECIES(?:\s*\+\s*$SPECIES)*""")
private val OPERATOR = Regex("""[-+*/×÷^=−·±]+""")

/** A calculation the application ran for a question. */
data class Calculation(
    val answer: String,
    val reading: String,
    val fromWords: Boolean,
)

/** What calculation makes of a worked solution the model wrote. */
enum class Agreement {
    /** Every line that can be read holds and the whole answer is reached. */
    AGREES,

    /** No line is wrong and no other answer is given, but the answer could not be confirmed from the words. */
    SILENT,

    /** A line or the answer is wrong. */
    DISAGREES,
}

/** The maths written inside sentences: each run of symbols around an "=". */
internal fun claims(text: String): List<String> =
    Latex
        .readable(text)
        .split(SENTENCE)
        .flatMap { sentence -> runs(sentence.replace(EQUALS_APART, " = ").trim()) }
        .filter { '=' in it && !it.startsWith("=") && !it.endsWith("=") }

private fun runs(sentence: String): List<String> {
    val runs = mutableListOf(mutableListOf<String>())
    for (word in sentence.split(' ').filter(String::isNotEmpty)) {
        if (OPERATOR.matches(word) || word.lowercase() == "or" || isMaths(word)) runs.last().add(word) else runs.add(mutableListOf())
    }
    return runs.map { it.joinToString(" ").removePrefix("or ").removeSuffix(" or") }.filter(String::isNotEmpty)
}

/** The application's own working of a question, and its opinion of anyone else's (plan Part 6.7). */
class Calculator(
    private val planner: MathPlanner = MathPlanner(),
    private val runner: ToolRunner = ToolRunner(),
) {
    /** Null when the question asks for no calculation this can do. */
    suspend fun calculate(
        question: String,
        modelMayRead: Boolean = false,
    ): Calculation? {
        val planned = planner.plan(question)?.takeIf { it.fromWords || modelMayRead } ?: return null
        val result = runner.run(planned.request)
        if (!result.verified) return null
        return Calculation(result.result, reading(planned.request), planned.fromWords)
    }

    fun agreement(
        problem: String,
        answer: String,
        solution: String,
    ): Agreement {
        reactionIn(problem, answer, solution)?.let { return it }
        val report = StepChecker().check(problem, claims(solution))
        val value = finalValue(problem, solution)
        return when {
            report is StepReport.Wrong -> Agreement.DISAGREES
            report is StepReport.Right && report.complete -> Agreement.AGREES
            value != null && value !in answer -> Agreement.DISAGREES
            else -> Agreement.SILENT
        }
    }

    /** For a balancing question, the last equation the solution writes is its answer. Null when it writes none. */
    private fun reactionIn(
        problem: String,
        answer: String,
        solution: String,
    ): Agreement? {
        if (ARROW.find(answer) == null || ARROW.find(problem) == null) return null
        val last =
            REACTION
                .findAll(Latex.readable(solution))
                .mapNotNull { reaction(it.value) }
                .lastOrNull() ?: return null
        return if (uneven(last).isEmpty()) Agreement.SILENT else Agreement.DISAGREES
    }

    private fun science(request: ToolRequest): String {
        val args = request.args
        return when (request.tool) {
            ToolName.BALANCE -> "balance ${args["reaction"]}"
            ToolName.MOLAR_MASS -> "molar mass of ${args["formula"]}, from IUPAC atomic weights"
            else -> "convert ${args["quantity"]} to ${args["to"]}"
        }
    }

    private fun reading(request: ToolRequest): String {
        val args = request.args
        val main = args["expression"] ?: args["equation"].orEmpty()
        return when (request.tool) {
            ToolName.SOLVE -> "solve $main" + args["unknown"]?.let { " for $it" }.orEmpty()
            ToolName.SIMPLIFY -> "simplify $main"
            ToolName.EVALUATE -> "work out $main"
            ToolName.COMPARE -> "compare $main with ${args["other"]}"
            ToolName.DIFFERENTIATE -> "differentiate $main"
            ToolName.INTEGRATE -> "integrate $main" + args["from"]?.let { " from $it to ${args["to"]}" }.orEmpty()
            ToolName.LIMIT -> "find the limit of $main as ${args["variable"] ?: "x"} goes to ${args["at"]}"
            ToolName.BALANCE, ToolName.MOLAR_MASS, ToolName.CONVERT -> science(request)
        }
    }
}
