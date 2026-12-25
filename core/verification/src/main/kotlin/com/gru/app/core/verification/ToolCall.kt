package com.gru.app.core.verification

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

private const val MAX_ARGUMENT = 200
private const val MAX_EQUATIONS = 4
private const val DEFAULT_TIMEOUT_MS = 500L

/** What the engine can be asked for (plan 8.6), with the arguments each takes; the first is required. */
enum class ToolName(
    val required: List<String>,
    val optional: List<String> = emptyList(),
) {
    SOLVE(listOf("equation"), listOf("unknown")),
    SIMPLIFY(listOf("expression")),
    EVALUATE(listOf("expression")),
    COMPARE(listOf("expression", "other")),
    DIFFERENTIATE(listOf("expression"), listOf("variable")),
    INTEGRATE(listOf("expression"), listOf("variable", "from", "to")),
    LIMIT(listOf("expression", "at"), listOf("variable")),
}

/** A checked request. Several equations are written in one argument, separated by ";". */
data class ToolRequest(
    val tool: ToolName,
    val args: Map<String, String>,
)

/** [verified] only when the engine computed [result]; otherwise [error] says why nothing is claimed. */
data class ToolResult(
    val result: String,
    val verified: Boolean,
    val method: Method? = null,
    val error: String? = null,
)

private fun text(value: Any?) = (value as? JsonPrimitive)?.content?.trim()

/**
 * The request in `{"tool": ..., argument: ...}`, or null: an unknown tool or argument, a missing one, or one too long
 * is refused whole. Empty strings count as absent.
 */
fun toolRequest(json: JsonObject): ToolRequest? {
    val tool = ToolName.entries.firstOrNull { it.name.equals(text(json["tool"]), ignoreCase = true) } ?: return null
    val given = json.filterKeys { it != "tool" }.mapValues { text(it.value) }.filterValues { it != "" }
    val allowed = tool.required + tool.optional
    val fits = given.all { (key, value) -> key in allowed && value != null && value.length <= MAX_ARGUMENT }
    if (!fits || !given.keys.containsAll(tool.required)) return null
    return ToolRequest(tool, given.mapValues { it.value!! })
}

/**
 * Runs one request on its own thread and gives up after [timeoutMs]. The work has no file or network access, and its
 * input is bounded, so an abandoned one ends by itself.
 */
class ToolRunner(
    private val engine: VerificationEngine = ExactEngine(),
    private val timeoutMs: Long = DEFAULT_TIMEOUT_MS,
) {
    private val threads = Executors.newCachedThreadPool { task -> Thread(task, "tool").apply { isDaemon = true } }

    fun run(request: ToolRequest): ToolResult {
        val work = threads.submit<ToolResult> { answer(request) }
        return try {
            work.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (_: TimeoutException) {
            work.cancel(true)
            ToolResult("", verified = false, error = "took too long")
        } catch (e: ExecutionException) {
            ToolResult("", verified = false, error = e.cause?.javaClass?.simpleName ?: "failed")
        }
    }

    private fun answer(request: ToolRequest): ToolResult {
        val args = request.args
        val main = args["expression"] ?: args["equation"].orEmpty()
        val variable = args["variable"] ?: "x"
        val made =
            when (request.tool) {
                ToolName.SOLVE -> engine.solve(main.split(';').take(MAX_EQUATIONS), args["unknown"])
                ToolName.SIMPLIFY -> engine.simplify(main)
                ToolName.EVALUATE -> engine.evaluate(main)
                ToolName.DIFFERENTIATE -> engine.differentiate(main, variable)
                ToolName.INTEGRATE -> engine.integrate(main, variable, args["from"], args["to"])
                ToolName.LIMIT -> engine.limit(main, args.getValue("at"), variable)
                ToolName.COMPARE -> compare(main, args.getValue("other"))
            }
        return when (made) {
            is MathResult.Found -> ToolResult(made.text, verified = true, method = made.method)
            is MathResult.CannotVerify -> ToolResult("", verified = false, error = made.reason)
        }
    }

    private fun compare(
        first: String,
        second: String,
    ): MathResult {
        val found = engine.equivalent(first, second)
        return when (found.sameness) {
            Sameness.SAME -> MathResult.Found("equal", found.method)
            Sameness.DIFFERENT -> MathResult.Found("not equal", found.method)
            Sameness.UNKNOWN -> MathResult.CannotVerify("cannot tell whether they are equal")
        }
    }
}
