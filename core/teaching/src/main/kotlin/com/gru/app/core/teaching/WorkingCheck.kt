package com.gru.app.core.teaching

import com.gru.app.core.model.ErrorType
import com.gru.app.core.model.MisconceptionFinding
import kotlin.math.abs

private val EXPRESSION = Regex("""[0-9x][0-9x.+*/×÷ -]*(?:=\s*-?[0-9x.+*/×÷ -]+)+|-?[0-9x][0-9x.+*/×÷ -]*=\s*-?[0-9x.+*/×÷ -]+""")
private val SEGMENT_END = Regex("""[\n;,]|\b(?:so|then|and|therefore)\b|[.](?!\d)""")
private val TERM = Regex("""([+-]?)(\d+(?:\.\d+)?)?(x)?""")
private val BARE_VALUE = Regex("""^\s*(?:x\s*=\s*)?(-?\d+(?:\.\d+)?)\s*$""")
private const val CLOSE = 1e-6

/** [a] times x plus [b]. */
private data class Line(
    val a: Double,
    val b: Double,
) {
    fun at(x: Double) = a * x + b
}

private fun sum(part: String): Line? {
    var a = 0.0
    var b = 0.0
    var end = 0
    for (match in TERM.findAll(part)) {
        val (sign, number, x) = match.destructured
        if (number.isEmpty() && x.isEmpty()) continue
        // A gap means something this reader does not understand, and a second term needs its sign.
        if (match.range.first != end || (end > 0 && sign.isEmpty())) return null
        val value = (number.ifEmpty { "1" }.toDouble()) * if (sign == "-") -1 else 1
        if (x.isEmpty()) b += value else a += value
        end = match.range.last + 1
    }
    return Line(a, b).takeIf { end == part.length && end > 0 }
}

// Products and quotients of plain numbers are worked before the sums.
private val PRODUCT = Regex("""(\d+(?:\.\d+)?)([*/×÷])(\d+(?:\.\d+)?)""")

private fun side(text: String): Line? {
    var part = text.filterNot(Char::isWhitespace)
    while (true) {
        val match = PRODUCT.find(part) ?: break
        val (left, sign, right) = match.destructured
        val by = right.toDouble()
        if ((sign == "/" || sign == "÷") && by == 0.0) return null
        val value = if (sign == "*" || sign == "×") left.toDouble() * by else left.toDouble() / by
        part = part.replaceRange(match.range, value.toBigDecimal().toPlainString())
    }
    return sum(part)
}

/**
 * Whether the match is all of an expression, and not the end of one this cannot read, such as the "2 = 9" of
 * "x^2 = 9" or of "v2 = 9".
 */
private fun whole(
    line: String,
    at: IntRange,
): Boolean {
    val before = line.substring(0, at.first)
    val after = line.substring(at.last + 1)
    val joined = before.lastOrNull()?.let { it.isLetter() || it == '_' } == true
    val continued = before.trimEnd().lastOrNull()?.let { it in "^()+-*/×÷√" } == true
    val runsOn = after.firstOrNull()?.isLetter() == true || after.trimStart().firstOrNull()?.let { it in "^(²³%" } == true
    return !joined && !continued && !runsOn
}

private fun shown(value: Double) = if (value == value.toLong().toDouble()) value.toLong().toString() else "%.3f".format(value)

/** Two sides said to be equal in [written]. */
private data class Sides(
    val written: String,
    val left: Line,
    val right: Line,
) {
    val unknown get() = left.a != 0.0 || right.a != 0.0

    /** Says outright what x is. */
    val solves get() = left == Line(1.0, 0.0) && right.a == 0.0

    fun holds(x: Double) = abs(left.at(x) - right.at(x)) <= tolerance
}

private val ROUNDED = Regex("""(?:^|=)\s*-?\d+\.(\d+)\s*$""")

/** Half of the last decimal written, where a side is a plain decimal such as the 3.33 of "10/3 = 3.33". */
private val Sides.tolerance: Double
    get() {
        val places =
            ROUNDED
                .find(written)
                ?.groupValues
                ?.get(1)
                ?.length ?: return CLOSE
        return maxOf(CLOSE, 0.5 * Math.pow(10.0, -places.toDouble()))
    }

/** What calculation says of a student's working. */
sealed interface Verdict {
    data class Right(
        val evidence: String,
    ) : Verdict

    data class Wrong(
        val finding: MisconceptionFinding,
    ) : Verdict

    /** Nothing here can be calculated. */
    data object Unknown : Verdict
}

/**
 * Checks arithmetic, and working on an equation in one unknown x of the first degree, by calculating (plan T5.6.2).
 * It is exact where it speaks and silent everywhere else.
 */
object WorkingCheck {
    /** The value of x that solves the first equation of [problem], if it is one this can solve. */
    fun solution(problem: String): Double? {
        // Only a whole equation: the "2 - 5x + 6 = 0" left over from "x^2 - 5x + 6 = 0" is not one.
        val sides =
            EXPRESSION
                .findAll(problem)
                .filter { whole(problem, it.range) }
                .map { it.value.split('=') }
                .firstOrNull { it.size == 2 } ?: return null
        val left = side(sides[0]) ?: return null
        val right = side(sides[1]) ?: return null
        val a = left.a - right.a
        return if (abs(a) < CLOSE) null else (right.b - left.b) / a
    }

    fun check(
        problem: String,
        work: String,
    ): Verdict {
        val x = solution(problem)
        val value = BARE_VALUE.find(work)?.groupValues?.get(1)
        val lines = if (value != null && x != null) listOf("x = $value") else work.split(SEGMENT_END)
        val pairs =
            lines
                .flatMap { line -> EXPRESSION.findAll(line).filter { whole(line, it.range) }.toList() }
                .flatMap { pairs(it.value.trim()) }
        val judged = pairs.filter { x != null || !it.unknown }
        val wrong = judged.firstOrNull { !it.holds(x ?: 0.0) }
        return when {
            wrong != null -> Verdict.Wrong(finding(wrong, x ?: 0.0))
            x != null && judged.any { it.solves } -> Verdict.Right("Putting x = ${shown(x)} back makes both sides equal.")
            else -> Verdict.Unknown
        }
    }

    /** Each neighbouring two of the sides written with "=" that can both be read. */
    private fun pairs(written: String) =
        written.split('=').map(::side).zipWithNext().mapNotNull { (left, right) ->
            if (left == null || right == null) null else Sides(written, left, right)
        }

    private fun finding(
        pair: Sides,
        x: Double,
    ) = if (pair.unknown) {
        MisconceptionFinding(
            pair.written,
            ErrorType.LOGIC,
            1f,
            "This line no longer holds for the value that solves the problem.",
            "What did you do to each side to get this line?",
        )
    } else {
        MisconceptionFinding(
            pair.written,
            ErrorType.ARITHMETIC,
            1f,
            "By calculation, one side is ${shown(pair.left.at(x))} and the other is ${shown(pair.right.at(x))}.",
            "Can you work that line out again?",
        )
    }
}
