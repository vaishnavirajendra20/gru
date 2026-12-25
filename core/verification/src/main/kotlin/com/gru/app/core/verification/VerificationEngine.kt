package com.gru.app.core.verification

private const val PLOT_POINTS = 200
private const val DIGITS = 10
private val LIMIT_FIGURES = java.math.MathContext(6)
private const val HOPITAL = 6

/** How a result was reached: exactly, or by numbers that agree closely. */
enum class Method {
    EXACT,
    NUMERIC,
}

sealed interface MathResult {
    /** [values] holds the numbers of [text] where there are any. */
    data class Found(
        val text: String,
        val method: Method,
        val values: List<Double> = emptyList(),
    ) : MathResult

    /** Nothing is claimed either way. */
    data class CannotVerify(
        val reason: String,
    ) : MathResult
}

data class Equivalence(
    val sameness: Sameness,
    val method: Method,
)

/** Deterministic maths (plan T6.2.1). Every answer is computed or refused; nothing is guessed. */
interface VerificationEngine {
    fun evaluate(expression: String): MathResult

    fun simplify(expression: String): MathResult

    /** One equation in one unknown, one equation for one letter in terms of the others, or a linear system. */
    fun solve(
        equations: List<String>,
        unknown: String? = null,
    ): MathResult

    fun equivalent(
        first: String,
        second: String,
    ): Equivalence

    fun differentiate(
        expression: String,
        variable: String = "x",
    ): MathResult

    /** The antiderivative without limits, the area between [from] and [to] with them. */
    fun integrate(
        expression: String,
        variable: String = "x",
        from: String? = null,
        to: String? = null,
    ): MathResult

    /** [at] is a number, "inf" or "-inf". */
    fun limit(
        expression: String,
        at: String,
        variable: String = "x",
    ): MathResult

    /** Points to draw; where the expression is not defined there is none. */
    fun plot(
        expression: String,
        from: Double,
        to: Double,
        variable: String = "x",
    ): List<Pair<Double, Double>>
}

/** A number for a reader: a whole number as it is, otherwise to ten significant figures. */
fun shown(value: Double): String =
    value
        .toBigDecimal()
        .round(java.math.MathContext(DIGITS))
        .stripTrailingZeros()
        .toPlainString()

private inline fun attempt(work: () -> MathResult): MathResult =
    try {
        work()
    } catch (e: MathError) {
        MathResult.CannotVerify(e.message.orEmpty())
    } catch (e: ArithmeticException) {
        MathResult.CannotVerify(e.message.orEmpty())
    }

private fun parsed(text: String) = Parser.parse(text).expr

/** An equation as "left minus right". */
internal fun equation(text: String): Expr {
    val sides = text.split('=')
    if (sides.size != 2) throw MathError("not one equation")
    return Expr.Add(parsed(sides[0]), Expr.Neg(parsed(sides[1])))
}

private fun exactly(value: Rational) = MathResult.Found(value.toString(), Method.EXACT, listOf(value.toDouble()))

private fun nearly(value: Double) = MathResult.Found(shown(value), Method.NUMERIC, listOf(value))

private fun system(
    fractions: List<Fraction>,
    letters: List<String>,
): MathResult {
    val found = Solver.system(fractions, letters) ?: throw MathError("there is not exactly one solution")
    val text = found.entries.joinToString(", ") { "${it.key} = ${it.value}" }
    return MathResult.Found(text, Method.EXACT, found.values.map(Rational::toDouble))
}

private fun single(
    fraction: Fraction,
    name: String,
): MathResult {
    val found = Solver.solve(fraction, name)
    val text =
        when {
            found.all -> "every value of $name"
            found.roots.isEmpty() -> "no real solutions"
            else -> found.roots.joinToString(" or ") { "$name = ${it.text}" }
        }
    return MathResult.Found(text, Method.EXACT, found.roots.map { it.value })
}

private fun number(text: String) = Fraction.of(parsed(text))?.value() ?: throw MathError("limits must be numbers")

private fun definite(
    expr: Expr,
    variable: String,
    from: Rational,
    to: Rational,
): MathResult {
    val fraction = Fraction.of(expr)
    if (fraction?.bottom?.value() == null || expr.variables().any { it != variable }) {
        return nearly(Calculus.area(expr, variable, from.toDouble(), to.toDouble()))
    }
    val whole = Calculus.antiderivative(expr, variable).by(variable)

    fun at(x: Rational) = whole.entries.fold(Rational.ZERO) { sum, (power, c) -> sum + c.value()!! * x.pow(power) }
    return exactly(at(to) - at(from))
}

/** The limit of a fraction of polynomials at [at], differentiating while both sides are zero there. */
private fun exactLimit(
    expr: Expr,
    variable: String,
    at: Rational,
): Rational? {
    var fraction = Fraction.of(expr)?.takeIf { f -> (f.top.names() + f.bottom.names()).all { it == variable } }

    fun value(p: Polynomial) = p.by(variable).entries.fold(Rational.ZERO) { sum, (power, c) -> sum + c.value()!! * at.pow(power) }
    var result: Rational? = null
    var tries = 0
    while (result == null && fraction != null && tries++ < HOPITAL) {
        val (top, bottom) = fraction
        val under = value(bottom)
        val both = under.isZero && value(top).isZero && !derived(bottom, variable).isZero
        if (!under.isZero) result = value(top) / under
        fraction = if (both) Fraction(derived(top, variable), derived(bottom, variable)) else null
    }
    return result
}

private fun derived(
    p: Polynomial,
    variable: String,
) = p.by(variable).entries.fold(Polynomial.constant(Rational.ZERO)) { sum, (power, c) ->
    if (power == 0) sum else sum + c * Polynomial.constant(Rational.of(power.toLong())) * Polynomial.letter(variable).pow(power - 1)
}

/** The engine built for this project (D-009): exact fractions and polynomials, numbers for the rest. */
class ExactEngine : VerificationEngine {
    override fun evaluate(expression: String): MathResult =
        attempt {
            val expr = parsed(expression)
            if (expr.variables().isNotEmpty()) throw MathError("there are letters with no value")
            val exact = Fraction.of(expr)?.value()
            if (exact != null) exactly(exact) else nearly(evaluate(expr, emptyMap()) ?: throw MathError("not defined"))
        }

    override fun simplify(expression: String): MathResult =
        attempt {
            val expr = parsed(expression)
            val fraction = Fraction.of(expr)
            when {
                fraction != null -> MathResult.Found(fraction.toString(), Method.EXACT)
                expr.variables().isEmpty() -> nearly(evaluate(expr, emptyMap()) ?: throw MathError("not defined"))
                else -> throw MathError("can only simplify polynomials and their fractions")
            }
        }

    override fun solve(
        equations: List<String>,
        unknown: String?,
    ): MathResult =
        attempt {
            val fractions = equations.map { Fraction.of(equation(it)) ?: throw MathError("cannot solve this kind of equation") }
            val letters = fractions.flatMap { it.top.names() + it.bottom.names() }.distinct().sorted()
            when {
                fractions.size > 1 -> system(fractions, letters)
                letters.size <= 1 -> single(fractions.single(), unknown ?: letters.firstOrNull() ?: "x")
                unknown != null -> MathResult.Found("$unknown = ${Solver.rearrange(fractions.single(), unknown)}", Method.EXACT)
                else -> throw MathError("say which letter to solve for")
            }
        }

    override fun equivalent(
        first: String,
        second: String,
    ): Equivalence =
        try {
            val a = parsed(first)
            val b = parsed(second)
            val left = Fraction.of(a)
            val right = Fraction.of(b)
            if (left != null && right != null) {
                Equivalence(if (left.same(right)) Sameness.SAME else Sameness.DIFFERENT, Method.EXACT)
            } else {
                Equivalence(sampled(a, b), Method.NUMERIC)
            }
        } catch (_: MathError) {
            Equivalence(Sameness.UNKNOWN, Method.EXACT)
        }

    override fun differentiate(
        expression: String,
        variable: String,
    ): MathResult =
        attempt {
            val result = Calculus.derivative(parsed(expression), variable)
            val tidy = Fraction.of(result)?.toString()
            MathResult.Found(tidy ?: Writer.write(result), Method.EXACT)
        }

    override fun integrate(
        expression: String,
        variable: String,
        from: String?,
        to: String?,
    ): MathResult =
        attempt {
            val expr = parsed(expression)
            if (from == null || to == null) {
                MathResult.Found("${Calculus.antiderivative(expr, variable)} + C", Method.EXACT)
            } else {
                definite(expr, variable, number(from), number(to))
            }
        }

    override fun limit(
        expression: String,
        at: String,
        variable: String,
    ): MathResult =
        attempt {
            val point =
                when (at.trim()) {
                    "inf", "∞" -> Double.POSITIVE_INFINITY
                    "-inf", "-∞" -> Double.NEGATIVE_INFINITY
                    else -> number(at).toDouble()
                }
            val expr = parsed(expression)
            val exact = if (point.isFinite()) exactLimit(expr, variable, number(at)) else null
            // Cancellation in doubles leaves only the first few figures to be trusted.
            exact?.let(::exactly) ?: nearly(
                Calculus
                    .limit(expr, variable, point)
                    .toBigDecimal()
                    .round(LIMIT_FIGURES)
                    .toDouble(),
            )
        }

    override fun plot(
        expression: String,
        from: Double,
        to: Double,
        variable: String,
    ): List<Pair<Double, Double>> =
        try {
            val expr = parsed(expression)
            (0..PLOT_POINTS).mapNotNull { i ->
                val x = from + (to - from) * i / PLOT_POINTS
                evaluate(expr, mapOf(variable to x))?.let { x to it }
            }
        } catch (_: MathError) {
            emptyList()
        }
}
