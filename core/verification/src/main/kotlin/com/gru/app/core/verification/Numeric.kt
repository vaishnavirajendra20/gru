package com.gru.app.core.verification

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

private const val TOLERANCE = 1e-9
private const val SAMPLES = 48
private const val NEEDED = 8

// Spread over small and larger, positive and negative values, none of them special.
private const val STEP = 0.6180339887498949
private const val SPAN = 9.7

/** The value in double arithmetic, or null where it is not defined. */
fun evaluate(
    expr: Expr,
    values: Map<String, Double> = emptyMap(),
): Double? {
    val result =
        when (expr) {
            is Expr.Num -> expr.value.toDouble()
            is Expr.Var -> values[expr.name]
            is Expr.Const -> expr.value
            is Expr.Neg -> evaluate(expr.of, values)?.unaryMinus()
            is Expr.Add -> both(expr.left, expr.right, values, Double::plus)
            is Expr.Mul -> both(expr.left, expr.right, values, Double::times)
            is Expr.Div -> both(expr.top, expr.bottom, values, Double::div)
            is Expr.Pow -> both(expr.base, expr.exponent, values) { a, b -> a.pow(b) }
            is Expr.Apply -> evaluate(expr.of, values)?.let { apply(expr.func, it) }
        }
    return result?.takeIf { it.isFinite() }
}

private fun both(
    left: Expr,
    right: Expr,
    values: Map<String, Double>,
    join: (Double, Double) -> Double,
): Double? {
    val a = evaluate(left, values) ?: return null
    val b = evaluate(right, values) ?: return null
    return join(a, b)
}

private fun apply(
    func: Func,
    of: Double,
): Double =
    when (func) {
        Func.SQRT -> sqrt(of)
        Func.SIN -> sin(of)
        Func.COS -> cos(of)
        Func.TAN -> tan(of)
        Func.ASIN -> asin(of)
        Func.ACOS -> acos(of)
        Func.ATAN -> atan(of)
        Func.LN -> ln(of)
        Func.LOG -> log10(of)
        Func.EXP -> exp(of)
        Func.ABS -> abs(of)
    }

fun close(
    a: Double,
    b: Double,
) = abs(a - b) <= TOLERANCE * maxOf(1.0, abs(a), abs(b))

/** The [index]th set of trial values for [names]. */
fun sample(
    names: List<String>,
    index: Int,
): Map<String, Double> =
    names
        .mapIndexed { place, name ->
            val part = ((index + 1) * STEP * (place + 1) + place * STEP * STEP) % 1.0
            name to (part * 2 - 1) * (if (index % 2 == 0) SPAN else 2.0)
        }.toMap()

enum class Sameness {
    SAME,
    DIFFERENT,
    UNKNOWN,
}

/**
 * Compares two expressions at many points. A difference is certain; agreement is very likely, not proved. Unknown
 * where too few points are defined or one is defined where the other is not.
 */
fun sampled(
    a: Expr,
    b: Expr,
): Sameness {
    val names = (a.variables() + b.variables()).sorted()
    var agreed = 0
    var lopsided = false
    for (index in 0 until SAMPLES) {
        val values = sample(names, index)
        val left = evaluate(a, values)
        val right = evaluate(b, values)
        if (left != null && right != null) {
            if (!close(left, right)) return Sameness.DIFFERENT
            agreed++
        } else {
            lopsided = lopsided || (left == null) != (right == null)
        }
    }
    val enough = if (names.isEmpty()) agreed > 0 else agreed >= NEEDED
    return if (enough && !lopsided) Sameness.SAME else Sameness.UNKNOWN
}
