package com.gru.app.core.assessment

import com.gru.app.core.verification.Fit
import com.gru.app.core.verification.Quantity
import com.gru.app.core.verification.judge

private val RELATION = Regex("^\\s*([A-Za-z])\\s*=\\s*([A-Za-z])\\s*([*/+\\-])\\s*([A-Za-z])\\s*$")
private val NUMBER_WITH_UNIT = Regex("-?\\d+(?:\\.\\d+)?(?:\\s?(?:[a-zA-ZΩ°]+(?:/[a-zA-Z]+)?(?:\\^-?\\d)?))?")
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
fun isValue(point: String) = Quantity.parse(point.trim()) != null

fun isRelation(point: String) = RELATION.matches(point.replace('×', '*').replace('÷', '/'))

/** The last number the answer arrives at, after its last "=" when it has one, judged against [expected]. */
fun valueFit(
    answer: String,
    expected: String,
): Fit? {
    val wanted = Quantity.parse(expected.trim()) ?: return null
    val end = answer.substringAfterLast('=')
    val found = NUMBER_WITH_UNIT.findAll(end).lastOrNull() ?: return null
    // A unit is compared only when the right answer has one.
    val written = if (wanted.unit.isEmpty()) found.value.takeWhile { it.isDigit() || it == '.' || it == '-' } else found.value
    val given = Quantity.parse(written.trim()) ?: return null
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
