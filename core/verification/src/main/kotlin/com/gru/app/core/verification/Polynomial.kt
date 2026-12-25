package com.gru.app.core.verification

private const val MAX_TERMS = 400
private const val MAX_POWER = 64

/** Letters with their powers, in name order; empty for a constant. */
typealias Monomial = List<Pair<String, Int>>

private fun Monomial.times(other: Monomial): Monomial =
    (this + other)
        .groupBy({ it.first }, { it.second })
        .map { (name, powers) -> name to powers.sum() }
        .sortedBy { it.first }

/** A polynomial in any number of letters, with exact coefficients. */
data class Polynomial(
    val terms: Map<Monomial, Rational>,
) {
    operator fun plus(other: Polynomial): Polynomial {
        val sum = HashMap(terms)
        other.terms.forEach { (key, value) -> sum[key] = (sum[key] ?: Rational.ZERO) + value }
        return Polynomial(sum.filterValues { !it.isZero })
    }

    operator fun unaryMinus() = Polynomial(terms.mapValues { -it.value })

    operator fun minus(other: Polynomial) = this + -other

    operator fun times(other: Polynomial): Polynomial {
        if (terms.size.toLong() * other.terms.size > MAX_TERMS * MAX_TERMS) throw MathError("too large to check")
        val product = HashMap<Monomial, Rational>()
        for ((left, a) in terms) {
            for ((right, b) in other.terms) {
                val key = left.times(right)
                product[key] = (product[key] ?: Rational.ZERO) + a * b
            }
        }
        if (product.size > MAX_TERMS) throw MathError("too large to check")
        return Polynomial(product.filterValues { !it.isZero })
    }

    fun pow(times: Int): Polynomial {
        if (times > MAX_POWER) throw MathError("power too large")
        return (1..times).fold(constant(Rational.ONE)) { all, _ -> all * this }
    }

    val isZero get() = terms.isEmpty()

    /** The value when there is no letter in it. */
    fun value(): Rational? = if (terms.keys.all { it.isEmpty() }) terms[emptyList()] ?: Rational.ZERO else null

    fun names(): Set<String> = terms.keys.flatMap { key -> key.map { it.first } }.toSet()

    /** The coefficient, itself a polynomial in the other letters, of each power of [name]. */
    fun by(name: String): Map<Int, Polynomial> =
        terms.entries
            .groupBy { (key, _) -> key.firstOrNull { it.first == name }?.second ?: 0 }
            .mapValues { (_, list) ->
                Polynomial(list.associate { (key, value) -> key.filterNot { it.first == name } to value })
            }

    /** As written in a book: highest power first, such as "2x^2 - 3x + 1". */
    override fun toString(): String {
        if (isZero) return "0"
        val order =
            terms.entries.sortedWith(
                compareByDescending<Map.Entry<Monomial, Rational>> { (key, _) -> key.sumOf { it.second } }
                    .thenByDescending { (_, value) -> value.sign }
                    .thenBy { (key, _) -> key.joinToString("") { it.first } },
            )
        return order
            .mapIndexed { index, (key, value) ->
                val minus = value.sign < 0
                val sign =
                    when {
                        index == 0 -> if (minus) "-" else ""
                        minus -> " - "
                        else -> " + "
                    }
                sign + written(key, if (minus) -value else value)
            }.joinToString("")
    }

    private fun written(
        key: Monomial,
        size: Rational,
    ): String {
        val letters = key.joinToString("") { (name, power) -> if (power == 1) name else "$name^$power" }
        return when {
            letters.isEmpty() -> size.toString()
            size == Rational.ONE -> letters
            size.isWhole -> "$size$letters"
            else -> "($size)$letters"
        }
    }

    companion object {
        fun constant(value: Rational) = Polynomial(if (value.isZero) emptyMap() else mapOf(emptyList<Pair<String, Int>>() to value))

        fun letter(name: String) = Polynomial(mapOf(listOf(name to 1) to Rational.ONE))
    }
}

/** One polynomial over another; [bottom] is never zero. */
data class Fraction(
    val top: Polynomial,
    val bottom: Polynomial = Polynomial.constant(Rational.ONE),
) {
    init {
        if (bottom.isZero) throw MathError("division by zero")
    }

    operator fun plus(other: Fraction) =
        if (bottom == other.bottom) {
            Fraction(top + other.top, bottom)
        } else {
            Fraction(top * other.bottom + other.top * bottom, bottom * other.bottom)
        }

    operator fun times(other: Fraction) = Fraction(top * other.top, bottom * other.bottom)

    operator fun div(other: Fraction) = Fraction(top * other.bottom, bottom * other.top)

    operator fun unaryMinus() = Fraction(-top, bottom)

    /** Whether the two agree wherever both are defined. */
    fun same(other: Fraction) = (top * other.bottom - other.top * bottom).isZero

    fun value(): Rational? {
        val up = top.value() ?: return null
        val down = bottom.value() ?: return null
        return up / down
    }

    override fun toString(): String {
        val down = bottom.value()
        return if (down != null) (top * Polynomial.constant(Rational.ONE / down)).toString() else overLine()
    }

    /** A fraction with letters below the line: "V/I" and "2E/v^2", with brackets only where they are needed. */
    private fun overLine(): String {
        // A fraction as the only number below the line is cleared upwards.
        val times =
            bottom.terms.values
                .singleOrNull()
                ?.let { Rational.of(it.bottom, java.math.BigInteger.ONE) }
        val scale = Polynomial.constant(times ?: Rational.ONE)
        val above = top * scale
        val below = (bottom * scale).toString()
        val bare = above.terms.size == 1 && above.terms.values.all { it.isWhole }
        val over = if (bare) above.toString() else "($above)"
        return "$over/${if (below.all { it.isLetterOrDigit() || it == '^' }) below else "($below)"}"
    }

    companion object {
        /** [expr] as a fraction of polynomials, or null when it holds a function, pi, e or an unusual power. */
        fun of(expr: Expr): Fraction? =
            when (expr) {
                is Expr.Num -> Fraction(Polynomial.constant(expr.value))
                is Expr.Var -> Fraction(Polynomial.letter(expr.name))
                is Expr.Neg -> of(expr.of)?.unaryMinus()
                is Expr.Add -> both(expr.left, expr.right, Fraction::plus)
                is Expr.Mul -> both(expr.left, expr.right, Fraction::times)
                is Expr.Div -> both(expr.top, expr.bottom, Fraction::div)
                is Expr.Pow -> power(expr)
                is Expr.Apply -> if (expr.func == Func.SQRT) of(expr.of)?.value()?.root()?.let { of(Expr.Num(it)) } else null
                is Expr.Const -> null
            }

        private fun both(
            left: Expr,
            right: Expr,
            join: (Fraction, Fraction) -> Fraction,
        ): Fraction? {
            val a = of(left) ?: return null
            val b = of(right) ?: return null
            return join(a, b)
        }

        private fun power(expr: Expr.Pow): Fraction? {
            val base = of(expr.base) ?: return null
            val times = of(expr.exponent)?.value()?.takeIf { it.isWhole } ?: return null
            if (times.top.abs() > MAX_POWER.toBigInteger()) throw MathError("power too large")
            val count = times.top.toInt()
            val raised = Fraction(base.top.pow(maxOf(count, -count)), base.bottom.pow(maxOf(count, -count)))
            return if (count >= 0) raised else Fraction(raised.bottom, raised.top)
        }
    }
}
