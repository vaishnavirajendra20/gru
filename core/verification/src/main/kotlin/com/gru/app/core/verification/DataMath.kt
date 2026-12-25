package com.gru.app.core.verification

import kotlin.math.sqrt

private const val MAX_VALUES = 1000
private const val MAX_SIZE = 6

/** Summary figures of a list of numbers; the variances are of the whole set and of a sample from it. */
data class Statistics(
    val mean: Rational,
    val median: Rational,
    val variance: Rational,
    val sampleVariance: Rational?,
) {
    val deviation get() = sqrt(variance.toDouble())

    companion object {
        fun of(values: List<Rational>): Statistics {
            if (values.isEmpty() || values.size > MAX_VALUES) throw MathError("give between 1 and $MAX_VALUES values")
            val count = Rational.of(values.size.toLong())
            val mean = values.reduce(Rational::plus) / count
            val sorted = values.sorted()
            val half = sorted.size / 2
            val median = if (sorted.size % 2 == 1) sorted[half] else (sorted[half - 1] + sorted[half]) / Rational.of(2)
            val squares = values.map { (it - mean).pow(2) }.reduce(Rational::plus)
            val sample = if (values.size > 1) squares / (count - Rational.ONE) else null
            return Statistics(mean, median, squares / count, sample)
        }
    }
}

/** A small exact matrix, row by row. */
data class Matrix(
    val rows: List<List<Rational>>,
) {
    init {
        val fits = rows.isNotEmpty() && rows.size <= MAX_SIZE && rows[0].size in 1..MAX_SIZE
        if (!fits || rows.any { it.size != rows[0].size }) throw MathError("not a matrix of at most $MAX_SIZE by $MAX_SIZE")
    }

    operator fun plus(other: Matrix): Matrix {
        if (rows.size != other.rows.size || rows[0].size != other.rows[0].size) throw MathError("sizes differ")
        return Matrix(rows.mapIndexed { i, row -> row.mapIndexed { j, value -> value + other.rows[i][j] } })
    }

    operator fun times(other: Matrix): Matrix {
        if (rows[0].size != other.rows.size) throw MathError("sizes do not fit")
        return Matrix(
            rows.map { row ->
                other.rows[0].indices.map { j ->
                    row.indices.fold(Rational.ZERO) { sum, k -> sum + row[k] * other.rows[k][j] }
                }
            },
        )
    }

    fun determinant(): Rational {
        if (rows.size != rows[0].size) throw MathError("only a square matrix has a determinant")
        if (rows.size == 1) return rows[0][0]
        return rows[0].indices.fold(Rational.ZERO) { sum, column ->
            val minor = Matrix(rows.drop(1).map { row -> row.filterIndexed { j, _ -> j != column } })
            val term = rows[0][column] * minor.determinant()
            if (column % 2 == 0) sum + term else sum - term
        }
    }

    fun inverse(): Matrix {
        val whole = determinant()
        if (whole.isZero) throw MathError("this matrix has no inverse")
        if (rows.size == 1) return Matrix(listOf(listOf(Rational.ONE / whole)))
        return Matrix(
            rows.indices.map { i ->
                rows.indices.map { j ->
                    val minor =
                        Matrix(rows.filterIndexed { r, _ -> r != j }.map { row -> row.filterIndexed { c, _ -> c != i } })
                    val term = minor.determinant() / whole
                    if ((i + j) % 2 == 0) term else -term
                }
            },
        )
    }

    override fun toString() = rows.joinToString("; ", "[", "]") { it.joinToString(", ") }
}
