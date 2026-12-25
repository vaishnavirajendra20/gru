package com.gru.app.core.verification

import java.math.BigInteger
import kotlin.math.abs
import kotlin.math.sqrt

private const val MAX_DEGREE = 12
private const val MAX_DIVISOR = 1_000_000L

/** One solution: [exact] when it is a fraction, otherwise [text] writes it with a root. */
data class Root(
    val value: Double,
    val exact: Rational?,
    val text: String = exact.toString(),
)

/** All the solutions; [all] when every value of the unknown solves it. */
data class Roots(
    val roots: List<Root>,
    val all: Boolean = false,
)

private fun rational(value: Rational) = Root(value.toDouble(), value)

/** Solutions of one equation in one unknown that is a polynomial, or a fraction of polynomials, in it. */
object Solver {
    fun solve(
        equation: Fraction,
        unknown: String,
    ): Roots {
        val top = equation.top.by(unknown).mapValues { it.value.value() ?: throw MathError("more than one unknown") }
        if (top.isEmpty()) return Roots(emptyList(), all = true)
        val degree = top.keys.max()
        if (degree > MAX_DEGREE) throw MathError("power too high to solve")
        val coefficients = List(degree + 1) { top[it] ?: Rational.ZERO }
        val below = equation.bottom.by(unknown).mapValues { it.value.value() ?: throw MathError("more than one unknown") }
        // A value that makes the bottom zero is not a solution.
        val found =
            polynomial(coefficients).distinctBy { it.text }.filterNot { root ->
                val exact = root.exact
                if (exact != null) {
                    below.entries.fold(Rational.ZERO) { sum, (power, c) -> sum + c * exact.pow(power) }.isZero
                } else {
                    close(below.entries.sumOf { (power, c) -> c.toDouble() * Math.pow(root.value, power.toDouble()) }, 0.0)
                }
            }
        return Roots(found.sortedBy { it.value })
    }

    /** [c] holds the coefficients from the constant up. */
    private fun polynomial(c: List<Rational>): List<Root> =
        when (c.size - 1) {
            0 -> {
                emptyList()
            }

            1 -> {
                listOf(rational(-c[0] / c[1]))
            }

            2 -> {
                quadratic(c[2], c[1], c[0])
            }

            else -> {
                val root = rationalRoot(c) ?: throw MathError("cannot solve this degree exactly")
                listOf(rational(root)) + polynomial(divide(c, root))
            }
        }

    private fun quadratic(
        a: Rational,
        b: Rational,
        c: Rational,
    ): List<Root> {
        val inside = b * b - Rational.of(4) * a * c
        if (inside.sign < 0) return emptyList()
        val twice = Rational.of(2) * a
        val exact = inside.root()
        if (exact != null) return listOf(rational((-b - exact) / twice), rational((-b + exact) / twice))
        val spread = sqrt(inside.toDouble())
        return listOf("-" to -spread, "+" to spread).map { (sign, part) ->
            Root((-b.toDouble() + part) / twice.toDouble(), null, "(${-b} $sign √$inside)/($twice)")
        }
    }

    private fun rationalRoot(c: List<Rational>): Rational? {
        if (c[0].isZero) return Rational.ZERO
        val common = c.fold(BigInteger.ONE) { all, q -> all * q.bottom / all.gcd(q.bottom) }
        val whole = c.map { it.top * common / it.bottom }
        val tops = divisors(whole.first())
        val bottoms = divisors(whole.last())
        return tops
            .asSequence()
            .flatMap { p ->
                bottoms.asSequence().flatMap { q -> sequenceOf(p, -p).map { Rational.of(it.toBigInteger(), q.toBigInteger()) } }
            }.firstOrNull { x -> c.foldRight(Rational.ZERO) { next, sum -> sum * x + next }.isZero }
    }

    private fun divisors(value: BigInteger): List<Long> {
        val size = value.abs()
        if (size > MAX_DIVISOR.toBigInteger()) throw MathError("numbers too large to solve exactly")
        val n = size.toLong()
        return (1..sqrt(abs(n.toDouble())).toLong()).filter { n % it == 0L }.flatMap { listOf(it, n / it) }.distinct()
    }

    /** Synthetic division by (x - [root]). */
    private fun divide(
        c: List<Rational>,
        root: Rational,
    ): List<Rational> {
        var carry = Rational.ZERO
        return c
            .drop(1)
            .asReversed()
            .map { next -> (next + carry * root).also { carry = it } }
            .asReversed()
    }

    /** [unknown] in terms of the other letters, when the equation is of the first degree in it. */
    fun rearrange(
        equation: Fraction,
        unknown: String,
    ): Fraction {
        val top = equation.top.by(unknown)
        if (top.keys.any { it > 1 } || 1 !in top) throw MathError("can only rearrange for a letter used once as a factor")
        var rest = -(top[0] ?: Polynomial.constant(Rational.ZERO))
        var factor = top.getValue(1)
        // Written with the minus above the line rather than below it.
        if (factor.terms.values.all { it.sign < 0 }) {
            rest = -rest
            factor = -factor
        }
        return Fraction(rest, factor)
    }

    /** Simultaneous linear equations by elimination; null when there is not exactly one solution. */
    fun system(
        equations: List<Fraction>,
        unknowns: List<String>,
    ): Map<String, Rational>? {
        val rows = equations.map { row(it.top, unknowns) }.toMutableList()
        for (column in unknowns.indices) {
            val pivot = (column until rows.size).firstOrNull { !rows[it][column].isZero } ?: return null
            rows[column] = rows[pivot].also { rows[pivot] = rows[column] }
            rows[column] = rows[column].let { line -> line.map { it / line[column] } }
            for (other in rows.indices.filter { it != column }) {
                val factor = rows[other][column]
                rows[other] = rows[other].mapIndexed { i, value -> value - factor * rows[column][i] }
            }
        }
        // A left-over equation that says 0 = 1 means no solution.
        if (rows.drop(unknowns.size).any { !it.last().isZero }) return null
        return unknowns.mapIndexed { i, name -> name to rows[i].last() }.toMap()
    }

    /** Coefficients of each unknown, then the constant moved to the right. */
    private fun row(
        polynomial: Polynomial,
        unknowns: List<String>,
    ): List<Rational> {
        val row = MutableList(unknowns.size + 1) { Rational.ZERO }
        for ((key, value) in polynomial.terms) {
            when {
                key.isEmpty() -> row[unknowns.size] = -value
                key.size == 1 && key[0].second == 1 && key[0].first in unknowns -> row[unknowns.indexOf(key[0].first)] = value
                else -> throw MathError("not a set of linear equations")
            }
        }
        return row
    }
}
