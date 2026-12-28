package com.gru.app.core.verification

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt

private const val KELVIN_ROUNDING = 0.2

private const val CLOSE_ENOUGH = 0.005
private const val TEN = 10.0

private val QUANTITY =
    Regex("""^\s*([+-]?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?)(?:\s*[×x*]\s*10\^\(?([+-]?\d+)\)?)?\s*(.*?)\s*\.?\s*$""")

/** A number with its unit, as written. [unit] is empty for a plain number. */
data class Quantity(
    val number: Double,
    val written: String,
    val unit: String,
    val measure: Measure,
) {
    /** The value in SI base units. */
    val si get() = number * measure.factor + measure.offset

    val dimension get() = measure.dimension

    /** Significant figures of the number as written; trailing zeros of a whole number are not counted. */
    val figures: Int
        get() {
            val digits = written.substringBefore('e').substringBefore('E').filter { it.isDigit() || it == '.' }
            val trimmed = digits.replace(".", "").trimStart('0')
            val counted = if ('.' in digits) trimmed else trimmed.trimEnd('0')
            return counted.length.coerceAtLeast(1)
        }

    /** This quantity in [unit], or null when that is another kind of quantity. */
    fun to(unit: String): Double? = Units.parse(unit)?.takeIf { it.dimension == dimension }?.let { (si - it.offset) / it.factor }

    companion object {
        /** "9.8 m/s^2", "3 × 10^8 m/s", "-4 °C" or a bare number. */
        fun parse(text: String): Quantity? {
            val match = QUANTITY.matchEntire(text) ?: return null
            val (first, power, unit) = match.destructured
            val number = (if (power.isEmpty()) first else "${first}e$power").toDoubleOrNull() ?: return null
            val measure = if (unit.isEmpty()) Measure(1.0, Dimension()) else Units.parse(unit) ?: return null
            return Quantity(number, first, unit, measure)
        }
    }
}

/** [value] rounded to [figures] significant figures. */
fun significant(
    value: Double,
    figures: Int,
): String = BigDecimal(value).round(MathContext(figures)).toPlainString()

/** How a student's quantity compares with the right one (plan T6.5.2). */
enum class Fit {
    CORRECT,
    UNIT_MISSING,
    WRONG_KIND_OF_UNIT,
    OFF_BY_A_POWER_OF_TEN,
    ROUNDED_TOO_FAR,
    WRONG_VALUE,
}

data class QuantityVerdict(
    val fit: Fit,
    val message: String,
)

private fun near(
    a: Double,
    b: Double,
) = abs(a - b) <= CLOSE_ENOUGH * maxOf(abs(a), abs(b))

/**
 * Compares two quantities in SI, so 36 km/h and 10 m/s agree. A value within half a percent is right, to allow for
 * rounding and for g taken as 9.8 or 9.81.
 */
fun judge(
    given: Quantity,
    expected: Quantity,
): QuantityVerdict =
    if (given.unit.isEmpty() && expected.unit.isNotEmpty()) {
        withoutUnit(given, expected)
    } else if (given.dimension != expected.dimension) {
        QuantityVerdict(
            Fit.WRONG_KIND_OF_UNIT,
            "${given.unit.ifEmpty { "No unit" }} measures ${given.dimension}, but the answer is ${expected.dimension}.",
        )
    } else {
        sameKind(given, expected)
    }

private fun withoutUnit(
    given: Quantity,
    expected: Quantity,
) = if (near(given.number, expected.number)) {
    QuantityVerdict(Fit.UNIT_MISSING, "The number is right. Give its unit: ${expected.unit}.")
} else {
    QuantityVerdict(Fit.WRONG_VALUE, "The number is not right, and it needs a unit.")
}

/** 298 K is 25 °C as closely as anyone writes it. */
private fun sameTemperature(
    given: Quantity,
    expected: Quantity,
) = given.measure.offset != expected.measure.offset && abs(given.si - expected.si) <= KELVIN_ROUNDING

private fun sameKind(
    given: Quantity,
    expected: Quantity,
): QuantityVerdict {
    val ratio = if (expected.si == 0.0) 0.0 else abs(given.si / expected.si)
    val power = if (ratio > 0) log10(ratio) else 0.0
    val tenfold = abs(power - power.roundToInt()) < CLOSE_ENOUGH && power.roundToInt() != 0 && given.si * expected.si > 0
    val short = given.unit == expected.unit && significant(expected.number, given.figures).toDouble() == given.number
    // Compared in the unit of the right answer, so that half a percent of 25 °C is not half a percent of 298 K.
    val there = (given.si - expected.measure.offset) / expected.measure.factor
    return when {
        near(there, expected.number) || sameTemperature(given, expected) -> {
            QuantityVerdict(Fit.CORRECT, "Right.")
        }

        tenfold -> {
            QuantityVerdict(Fit.OFF_BY_A_POWER_OF_TEN, "Out by a factor of ${tenTo(power.roundToInt())}. Check the prefixes.")
        }

        short -> {
            QuantityVerdict(Fit.ROUNDED_TOO_FAR, "Rounded to ${given.figures} significant figure(s); give more.")
        }

        else -> {
            QuantityVerdict(Fit.WRONG_VALUE, "The value is not right.")
        }
    }
}

private fun tenTo(power: Int) =
    BigDecimal
        .valueOf(TEN)
        .pow(abs(power))
        .stripTrailingZeros()
        .toPlainString()
