package com.gru.app.core.assessment

import com.gru.app.core.verification.Fit
import com.gru.app.core.verification.Quantity
import com.gru.app.core.verification.judge
import kotlin.math.sqrt

private val RELATION = Regex("^\\s*([A-Za-z])\\s*=\\s*([A-Za-z])\\s*([*/+\\-])\\s*([A-Za-z])\\s*$")
private val NUMBER =
    Regex("""(?<![A-Za-z_\d.^])-?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?(?:\s*[×x*]\s*10\^\(?[+-]?\d+\)?)?(?:\s*/\s*\d+(?:\.\d+)?)?""")
private val THOUSANDS = Regex("""(?<=\d),(?=\d{3}(?!\d))""")
private val ASIDE = Regex("""\([^()]*[A-Za-z][^()]*=[^()]*\)|\((?:since|as|because|where|when|with|if)\b[^()]*\)""")
private val RAISED = Regex("""10([⁻⁰¹²³⁴⁵⁶⁷⁸⁹]+)""")
private const val RAISED_DIGITS = "⁰¹²³⁴⁵⁶⁷⁸⁹"
private val NAMED = Regex("""^[A-Za-z]\s*=\s*""")
private const val UNIT_WORDS = 4
private val PI_TIMES = Regex("""(?<![\d.])(\d+(?:\.\d+)?)?\s?π""")
private val SPACED_MINUS = Regex("""(^|=)\s*-\s+(?=\d)""")

// Only the root of a plain number: "√(9+16)" and "√(2gh)" are left as written.
private val ROOT = Regex("""(?:√|\bsqrt)\s*(?:\(\s*(\d+(?:\.\d+)?)\s*\)|(\d+(?:\.\d+)?)(?![\d.A-Za-z]))""")
private val SPACES = Regex("\\s+")

/** Signs written the school way, put the way they are compared. */
private fun plain(text: String) =
    text
        .replace('×', '*')
        .replace('÷', '/')
        .replace('·', '*')
        .replace("−", "-")
        .replace(Regex("(?<=\\d)\\s*[xX]\\s*(?=\\d)"), "*")
        .replace(SPACES, "")

/** True when [point] is a number, perhaps with a unit. */
fun isValue(point: String) = wanted(point) != null

/** The value a mark scheme asks for: "4 m/s", "x = 4", "3/4" or "−9.8". */
private fun wanted(expected: String): Quantity? {
    val right = tidy(expected).trim().replace(NAMED, "")
    return if (NUMBER.matchEntire(right) != null) quantity(right, "") else Quantity.parse(right)
}

fun isRelation(point: String) = RELATION.matches(point.replace('×', '*').replace('÷', '/'))

/** The signs and separators a student writes, put the way a number is read. */
private fun tidy(text: String) =
    text
        .replace('−', '-')
        .replace('–', '-')
        .replace(SPACED_MINUS, "$1-")
        .replace(PI_TIMES) { (it.groupValues[1].toDoubleOrNull() ?: 1.0).times(Math.PI).toString() }
        .replace(ROOT) { sqrt((it.groupValues[1] + it.groupValues[2]).toDouble()).toString() }
        .replace(THOUSANDS, "")
        .replace(RAISED) { found ->
            "10^" + found.groupValues[1].map { if (it == '⁻') '-' else '0' + RAISED_DIGITS.indexOf(it) }.joinToString("")
        }

/** A number, a fraction of two numbers included, followed by [unit]; null when the unit is not one. */
private fun quantity(
    number: String,
    unit: String,
): Quantity? {
    val parts = number.split('/')
    if (parts.size == 1) return Quantity.parse("$number $unit".trim())
    val top = Quantity.parse(parts[0].trim()) ?: return null
    val bottom = parts[1].trim().toDoubleOrNull()?.takeIf { it != 0.0 } ?: return null
    return Quantity.parse("${(top.number / bottom).toBigDecimal().toPlainString()} $unit".trim())
}

/** The number at [found] with the longest unit that follows it, so that "20 m/s after" reads as 20 m/s. */
private fun read(
    text: String,
    found: MatchResult,
): Quantity? {
    val words =
        text
            .substring(found.range.last + 1)
            .trimStart()
            .split(Regex("""\s+"""))
            .take(UNIT_WORDS)
            .map { it.trimEnd('.', ',', ';', ':', ')') }
    return (words.size downTo 1).firstNotNullOfOrNull { count -> quantity(found.value, words.take(count).joinToString(" ")) }
        ?: quantity(found.value, "")
}

/** Every number here has a unit, and none is of the kind that was asked for. */
private fun allOtherKinds(
    found: List<Quantity>,
    wanted: Quantity,
) = found.isNotEmpty() && found.all { it.unit.isNotEmpty() && it.dimension != wanted.dimension }

private fun quantities(text: String) = NUMBER.findAll(text).mapNotNull { read(text, it) }.toList()

/**
 * The number the answer arrives at, judged against [expected]: after its last "=" when it has one, and of the same
 * kind of unit as the right answer when there is such a one.
 */
fun valueFit(
    answer: String,
    expected: String,
): Fit? {
    val wanted = wanted(expected) ?: return null
    val said = tidy(answer).replace(ASIDE, " ")
    var found = quantities(said.substringAfterLast('='))
    // "... = 12 J, using KE = 1/2 m v²": the last "=" is the formula, so the answer is looked for before it.
    if (wanted.unit.isNotEmpty() && allOtherKinds(found, wanted)) {
        found =
            said
                .split('=')
                .flatMap(::quantities)
                .filter { it.dimension == wanted.dimension }
                .ifEmpty { found }
    }
    // A unit is compared only when the right answer has one.
    val given =
        if (wanted.unit.isEmpty()) {
            found.lastOrNull()?.let { Quantity(it.number, it.written, "", wanted.measure) }
        } else {
            found.lastOrNull { it.unit.isNotEmpty() && it.dimension == wanted.dimension } ?: found.lastOrNull()
        } ?: return null
    return judge(given, wanted).fit
}

/** The method is shown when the relation is written, as itself or with numbers put in with the right operation. */
fun methodShown(
    answer: String,
    relation: String,
): Boolean {
    val parts = RELATION.find(relation.replace('×', '*').replace('÷', '/')) ?: return false
    val (result, left, sign, right) = parts.destructured
    val said = plain(answer)
    val written =
        buildList {
            add("$result=$left$sign$right")
            add("$left$sign$right")
            if (sign == "*") add("$result=$left$right")
        }
    if (written.any { it in said }) return true
    val numbers = Regex("\\d+(?:\\.\\d+)?\\${sign}\\d+(?:\\.\\d+)?")
    return numbers.containsMatchIn(said)
}
