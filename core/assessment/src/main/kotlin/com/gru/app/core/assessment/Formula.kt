package com.gru.app.core.assessment

import com.gru.app.core.model.Level
import com.gru.app.core.model.Question
import com.gru.app.core.model.QuestionType
import com.gru.app.core.verification.ExactEngine
import com.gru.app.core.verification.MathResult
import com.gru.app.core.verification.shown
import com.gru.app.core.verification.significant

// Only the whole of a relation: the "E = m*c" of "E = m*c^2" says something else.
private val RELATION =
    Regex("\\b([A-Za-z]) ?= ?([A-Za-z]) ?([*×/÷]) ?([A-Za-z])(?![A-Za-z0-9_(])(?!\\s*[\\^*×/÷²³])(?!\\s*[+\\-]\\s*\\w)")
private const val FIGURES = 3
private val VALUES = listOf(2, 3, 4, 5, 6, 8)

/** A relation "y = a * b" or "y = a / b" a passage states, with what it calls each letter. */
data class Formula(
    val result: String,
    val left: String,
    val right: String,
    val divides: Boolean,
    val sentence: String,
    val names: Map<String, String>,
) {
    val written get() = "$result = $left ${if (divides) "/" else "*"} $right"

    fun name(letter: String) = names[letter]?.let { "$it ($letter)" } ?: letter
}

private fun nameOf(
    letter: String,
    text: String,
): String? {
    val found = Regex("\\b$letter is (?:the )?([a-z][a-z ]*?)(?= in | and |,|\\.|$)").find(text)
    return found?.groupValues?.get(1)?.trim()
}

fun formulaIn(text: String): Formula? {
    val sentence = sentences(text).firstOrNull { RELATION.containsMatchIn(it) } ?: return null
    val (result, left, sign, right) = RELATION.find(sentence)!!.destructured
    val names = listOf(result, left, right).mapNotNull { letter -> nameOf(letter, text)?.let { letter to it } }.toMap()
    return Formula(result, left, right, sign == "/" || sign == "÷", sentence, names)
}

/** Numbers for one use of a formula; the value is computed by the maths engine, never by a model. */
data class Worked(
    val left: Int,
    val right: Int,
    val value: String,
)

fun Formula.worked(seed: Int): Worked? {
    val first = VALUES[Math.floorMod(seed, VALUES.size)]
    val second = VALUES[Math.floorMod(seed / VALUES.size + 1, VALUES.size)]
    // A division is made to come out whole.
    val top = if (divides) first * second else first
    val found = ExactEngine().evaluate("$top ${if (divides) "/" else "*"} $second") as? MathResult.Found ?: return null
    return found.values.firstOrNull()?.let { Worked(top, second, shown(it)) }
}

/** A multiple-choice calculation whose wrong options are the usual slips: the other operations. */
class FormulaMcq : QuestionMaker {
    override val type = QuestionType.MCQ

    override suspend fun make(slot: Slot): Question? {
        val formula = formulaIn(slot.text) ?: return null
        val (a, b, value) = formula.worked(slot.seed) ?: return null
        val slips =
            listOf(
                (a + b).toString() to "Added the two values instead.",
                (a - b).toString() to "Subtracted one value from the other.",
                (if (formula.divides) (a * b).toString() else significant(a.toDouble() / b, FIGURES)) to "Used the inverse operation.",
            )
        val wrong = slips.filter { it.first != value }.distinctBy { it.first }
        val question =
            "Using ${formula.written}, what is ${formula.name(formula.result)} when ${formula.name(formula.left)} = $a " +
                "and ${formula.name(formula.right)} = $b?"
        val options = listOf(value) + wrong.map { it.first }
        val why = listOf("${formula.written} gives $value.") + wrong.map { it.second }
        return choice(slot.copy(level = Level.APPLICATION), question, options, 0, why, formula.sentence)
    }
}
