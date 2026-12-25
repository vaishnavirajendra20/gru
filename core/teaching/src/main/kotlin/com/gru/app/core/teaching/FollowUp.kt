package com.gru.app.core.teaching

import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.Depth
import com.gru.app.core.model.HelpMove
import com.gru.app.core.model.StudyAction

/** One earlier question of this session and what was answered. [problem] is set when the answer was a hint. */
data class Exchange(
    val question: String,
    val answer: String,
    val request: ActionRequest? = null,
    val problem: String? = null,
    val strategy: String? = null,
)

/** A follow-up leans on at most this many earlier exchanges, so what is carried stays small (plan T5.7.1). */
const val MOST_RECENT = 4

private const val MOST_REFERENT = 600
private const val LONGEST_FOLLOW_UP = 14

private fun pattern(text: String) = Regex(text, RegexOption.IGNORE_CASE)

private val SIMPLER =
    pattern(
        """\b(simpler|more simply|in simple(r)? (words|terms)|(a )?(different|another) way|make (it|that) (easier|simple)|""" +
            """(i )?(still )?(do not|don't|dont|did not|didn't) (understand|get)( (it|that|this))?( at all)?\s*[.!?]*$|""" +
            """(i('m| am) )?(still )?confused)""",
    )
private val DEEPER = pattern("""\b(more detail|go deeper|tell me more|more about (it|that|this)|explain (it |that )?further)\b""")
private val STEP = pattern("""\b(step (\d+)|(that|this|the last|the previous|the first|the second|the third) step)\b""")
private val FORMULA = pattern("""\b(that|this|the previous|the last|the same|the above) (formula|equation|rule|law)\b""")
private val REFERS =
    pattern(
        """^\s*(but |and |so |ok(ay)? )?(why|how come)\s*(is (that|this|it)( so)?)?\s*[?.!]*$|""" +
            """\bwhat (does|do) (that|this|it) mean\b|\b(why|how) (is|does|did) (that|this|it)\b|""" +
            """\bwhat about (it|that|this)\b|\b(explain|prove|show) (that|this|it)( again)?\s*[?.!]*$|\ban example of (that|this|it)\b""",
    )
private val ORDINALS = mapOf("first" to 1, "second" to 2, "third" to 3)
private val FORMULA_SHAPE = Regex("""[\p{L}\p{N}_^()]+(\s*[=]\s*)[^.;\n]{1,60}?(?=[.;,]?(\s+[a-z]{3,}|\s*$|[.;]))""")

/**
 * Works out what a follow-up such as "why?", "that step" or "explain that more simply" points at, from the last few
 * exchanges and not from the whole transcript. A message that stands on its own comes back unchanged.
 */
object FollowUp {
    fun resolve(
        request: ActionRequest,
        recent: List<Exchange>,
    ): ActionRequest {
        val typed = request.question?.trim().orEmpty()
        val last = recent.lastOrNull()
        val standsAlone =
            request.action != StudyAction.ASK || request.help != null || request.text.isNotBlank() ||
                typed.split(' ').size > LONGEST_FOLLOW_UP
        if (last == null || typed.isEmpty() || standsAlone) return request
        return when {
            SIMPLER.containsMatchIn(typed) -> again(request, last, Depth.BEGINNER)
            DEEPER.containsMatchIn(typed) -> again(request, last, Depth.ADVANCED)
            else -> pointed(request, typed, recent.takeLast(MOST_RECENT))
        }
    }

    /** The last thing asked, at another depth; after a hint, the next help with the same problem. */
    private fun again(
        request: ActionRequest,
        last: Exchange,
        depth: Depth,
    ): ActionRequest {
        if (last.problem != null) return request.copy(question = last.problem, help = HelpMove.STUCK)
        val before = last.request
        return before?.copy(depth = depth, teachingMode = request.teachingMode) ?: request.copy(question = last.question, depth = depth)
    }

    private fun pointed(
        request: ActionRequest,
        typed: String,
        recent: List<Exchange>,
    ): ActionRequest {
        val last = recent.last()
        val referent =
            when {
                STEP.containsMatchIn(typed) -> step(typed, last.answer)
                FORMULA.containsMatchIn(typed) -> formula(recent)
                REFERS.containsMatchIn(typed) -> last.answer
                else -> null
            } ?: return request
        val topic = last.request?.text?.takeIf { it.isNotBlank() } ?: last.question
        return request.copy(question = "$typed (following on from: $topic)", text = referent.take(MOST_REFERENT))
    }

    private fun step(
        typed: String,
        answer: String,
    ): String? {
        val steps = HintLadder.steps(answer)
        val found = STEP.find(typed) ?: return null
        val number = found.groupValues[2].toIntOrNull() ?: ORDINALS[found.groupValues[3].lowercase().removePrefix("the ")]
        return if (number == null) steps.lastOrNull() else steps.getOrNull(number - 1) ?: answer
    }

    /** The latest formula said in this session. */
    private fun formula(recent: List<Exchange>): String? =
        recent.asReversed().firstNotNullOfOrNull { exchange ->
            FORMULA_SHAPE.findAll(exchange.answer + " ").lastOrNull()?.value
                ?: FORMULA_SHAPE.findAll(exchange.question + " ").lastOrNull()?.value
        }
}
