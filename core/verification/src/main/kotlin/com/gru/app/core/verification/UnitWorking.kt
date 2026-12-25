package com.gru.app.core.verification

import com.gru.app.core.model.ErrorType

private val OPERATOR = Regex("""\s+([*/+×÷−-])\s+""")

/** A side such as "5 m/s * 3 s": quantities joined by operators written with spaces around them. */
private fun side(text: String): Pair<Double, Dimension>? {
    val operators = OPERATOR.findAll(text).map { it.groupValues[1] }.toList()
    val values = text.split(OPERATOR).map { Quantity.parse(it.trim()) ?: return null }
    // Products and quotients first, then sums.
    val sums = mutableListOf(values.first().si to values.first().dimension)
    val signs = mutableListOf<Int>()
    for ((operator, next) in operators.zip(values.drop(1))) {
        val (value, dimension) = sums.last()
        when (operator) {
            "*", "×" -> {
                sums[sums.lastIndex] = value * next.si to dimension * next.dimension
            }

            "/", "÷" -> {
                sums[sums.lastIndex] = value / next.si to dimension / next.dimension
            }

            else -> {
                sums += next.si to next.dimension
                signs += if (operator == "+") 1 else -1
            }
        }
    }
    var total = sums.first()
    for ((sign, term) in signs.zip(sums.drop(1))) {
        if (term.second != total.second) throw MathError("cannot add ${term.second} to ${total.second}")
        total = total.first + sign * term.first to total.second
    }
    return total
}

/** Working written with units, such as "distance = 5 m/s * 3 s = 15 m" (plan T6.5.2, T6.5.3). */
object UnitWorking {
    /** Null when no line holds two sides of quantities with a unit among them. */
    fun check(steps: List<String>): StepReport? {
        var checked = 0
        for ((index, line) in steps.withIndex()) {
            val sides = line.split('=', '≈').map(String::trim)
            // A label such as "v =" or "distance =" says what is being found.
            val written = sides.dropWhile { it.isNotEmpty() && it.all { c -> c.isLetter() || c == ' ' || c == '_' } }
            if (written.size < 2 || written.none { part -> part.any(Char::isLetter) }) continue
            val wrong = compare(written)
            if (wrong != null) return StepReport.Wrong(index, line, wrong.type, wrong.why)
            checked++
        }
        return StepReport.Right(complete = false, checked).takeIf { checked > 0 }
    }

    private fun compare(written: List<String>): Judged.Bad? =
        try {
            val read = written.map { side(it) }
            read.zipWithNext().firstNotNullOfOrNull { (left, right) ->
                when {
                    left == null || right == null -> {
                        null
                    }

                    left.second != right.second -> {
                        Judged.Bad(ErrorType.UNITS, "One side is ${left.second} and the other is ${right.second}.")
                    }

                    !matches(right.first, left.first, written.last().substringBefore(' ')) && !rounded(left.first, right.first) -> {
                        Judged.Bad(ErrorType.ARITHMETIC, "The two sides do not come to the same value.")
                    }

                    else -> {
                        null
                    }
                }
            }
        } catch (e: MathError) {
            Judged.Bad(ErrorType.UNITS, e.message.orEmpty())
        }

    private fun rounded(
        a: Double,
        b: Double,
    ) = kotlin.math.abs(a - b) <= ROUNDING_SHARE * maxOf(kotlin.math.abs(a), kotlin.math.abs(b))

    private const val ROUNDING_SHARE = 0.005
}
