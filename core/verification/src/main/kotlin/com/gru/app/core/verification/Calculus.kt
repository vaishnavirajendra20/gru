package com.gru.app.core.verification

import kotlin.math.abs

private const val INTERVALS = 2000
private const val AGREE = 1e-6
private const val FIRST_STEP = 1e-3
private const val LAST_STEP = 1e-7
private const val FAR = 1e4
private const val FARTHER = 1e8
private const val THIRD = 3
private const val MIDPOINT = 4
private const val LOG_BASE = 10L
private const val SLACK = 10

private fun num(value: Long) = Expr.Num(Rational.of(value))

object Calculus {
    fun derivative(
        expr: Expr,
        by: String,
    ): Expr {
        if (by !in expr.variables()) return num(0)
        return when (expr) {
            is Expr.Var -> {
                num(1)
            }

            is Expr.Neg -> {
                Expr.Neg(derivative(expr.of, by))
            }

            is Expr.Add -> {
                Expr.Add(derivative(expr.left, by), derivative(expr.right, by))
            }

            is Expr.Mul -> {
                Expr.Add(Expr.Mul(derivative(expr.left, by), expr.right), Expr.Mul(expr.left, derivative(expr.right, by)))
            }

            is Expr.Div -> {
                Expr.Div(
                    Expr.Add(
                        Expr.Mul(derivative(expr.top, by), expr.bottom),
                        Expr.Neg(Expr.Mul(expr.top, derivative(expr.bottom, by))),
                    ),
                    Expr.Pow(expr.bottom, num(2)),
                )
            }

            is Expr.Pow -> {
                power(expr, by)
            }

            is Expr.Apply -> {
                Expr.Mul(outer(expr.func, expr.of), derivative(expr.of, by))
            }

            is Expr.Num, is Expr.Const -> {
                num(0)
            }
        }
    }

    private fun power(
        expr: Expr.Pow,
        by: String,
    ): Expr {
        val (base, exponent) = expr
        return when {
            by !in exponent.variables() -> {
                Expr.Mul(Expr.Mul(exponent, Expr.Pow(base, Expr.Add(exponent, num(-1)))), derivative(base, by))
            }

            by !in base.variables() -> {
                Expr.Mul(Expr.Mul(expr, Expr.Apply(Func.LN, base)), derivative(exponent, by))
            }

            else -> {
                throw MathError("cannot differentiate a power of this kind")
            }
        }
    }

    private fun outer(
        func: Func,
        of: Expr,
    ): Expr {
        val square = Expr.Pow(of, num(2))
        val rest = Expr.Apply(Func.SQRT, Expr.Add(num(1), Expr.Neg(square)))
        return when (func) {
            Func.SQRT -> Expr.Div(num(1), Expr.Mul(num(2), Expr.Apply(Func.SQRT, of)))
            Func.SIN -> Expr.Apply(Func.COS, of)
            Func.COS -> Expr.Neg(Expr.Apply(Func.SIN, of))
            Func.TAN -> Expr.Div(num(1), Expr.Pow(Expr.Apply(Func.COS, of), num(2)))
            Func.ASIN -> Expr.Div(num(1), rest)
            Func.ACOS -> Expr.Div(num(-1), rest)
            Func.ATAN -> Expr.Div(num(1), Expr.Add(num(1), square))
            Func.LN -> Expr.Div(num(1), of)
            Func.LOG -> Expr.Div(num(1), Expr.Mul(of, Expr.Apply(Func.LN, num(LOG_BASE))))
            Func.EXP -> Expr.Apply(Func.EXP, of)
            Func.ABS -> throw MathError("abs has no derivative at zero")
        }
    }

    /** The antiderivative of a polynomial in [by], without the constant. */
    fun antiderivative(
        expr: Expr,
        by: String,
    ): Polynomial {
        val fraction = Fraction.of(expr)
        val below = fraction?.bottom?.value() ?: throw MathError("only polynomials can be integrated exactly")
        val terms =
            fraction.top.terms.entries.associate { (key, value) ->
                val power = key.firstOrNull { it.first == by }?.second ?: 0
                val raised = (key.filterNot { it.first == by } + (by to power + 1)).sortedBy { it.first }
                raised to value / below / Rational.of(power + 1L)
            }
        return Polynomial(terms)
    }

    /** Simpson's rule, trusted only when halving the strips changes nothing. */
    fun area(
        expr: Expr,
        by: String,
        from: Double,
        to: Double,
    ): Double {
        fun simpson(strips: Int): Double {
            val width = (to - from) / strips
            var sum = 0.0
            for (i in 0..strips) {
                val y = evaluate(expr, mapOf(by to from + i * width)) ?: throw MathError("not defined over the whole range")
                val weight =
                    when {
                        i == 0 || i == strips -> 1
                        i % 2 == 1 -> MIDPOINT
                        else -> 2
                    }
                sum += weight * y
            }
            return sum * width / THIRD
        }
        val fine = simpson(INTERVALS * 2)
        if (abs(fine - simpson(INTERVALS)) > AGREE * maxOf(1.0, abs(fine))) throw MathError("the integral does not settle")
        return fine
    }

    /** The value [expr] settles on as [by] nears [at] from both sides; [at] may be infinite. */
    fun limit(
        expr: Expr,
        by: String,
        at: Double,
    ): Double {
        val points =
            if (at.isInfinite()) {
                val sign = if (at > 0) 1 else -1
                listOf(sign * FAR, sign * FARTHER)
            } else {
                listOf(at - FIRST_STEP, at + FIRST_STEP, at - LAST_STEP, at + LAST_STEP)
            }
        val values = points.map { evaluate(expr, mapOf(by to it)) ?: throw MathError("not defined near there") }
        val near = values.takeLast(if (at.isInfinite()) 1 else 2)
        val rough = values.dropLast(near.size)
        val settled = near.average()
        val scale = maxOf(1.0, abs(settled))
        val apart = near.max() - near.min()
        // Closer in must agree better than farther out, or it is only passing by.
        if (apart > FIRST_STEP * scale / 2 || rough.any { abs(it - settled) > scale / SLACK }) throw MathError("no limit found")
        return settled
    }
}
