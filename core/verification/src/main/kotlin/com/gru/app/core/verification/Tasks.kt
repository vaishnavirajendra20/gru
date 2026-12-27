package com.gru.app.core.verification

import com.gru.app.core.model.ErrorType

private const val TRIALS = 12
private const val TWICE = "Do you mean 1/(2x) or (1/2)x? Add brackets."
private const val NOT_MATHS = "I can only check maths here. Can you write this step as an equation or expression?"

private fun read(text: String) = sides(text)

private fun words(line: String) = if (line.any(Char::isDigit) || '=' in line) Judged.Ask(NOT_MATHS) else Judged.Skip

/** A plain decimal, with its sign, as it stands on a line; empty for anything else. */
private fun asWritten(expr: Expr): String =
    when (expr) {
        is Expr.Num -> expr.value.toDouble().toString()
        is Expr.Neg -> asWritten(expr.of).let { if (it.isEmpty()) it else "-$it" }
        else -> ""
    }

/** Which of [roots] the value found for [claim] is, allowing for a rounded decimal; -1 when none. */
private fun indexAmong(
    roots: List<Double>,
    value: Double,
    claim: Claim,
): Int {
    val written = asWritten(claim.right)
    return roots.indexOfFirst { matches(value, it, written) }
}

/** An equation in one unknown: every line must keep the same solutions. */
internal class EquationTask(
    private val problem: Claim,
    private val name: String,
    private val roots: List<Double>,
) : Task {
    private var last = listOf(problem)
    private val found = mutableSetOf<Int>()
    private var index = 0
    private var shrankAt: Int? = null

    override val complete get() = found.size == roots.size

    override fun seen(index: Int) {
        this.index = index
    }

    override fun judge(line: String): Judged {
        val none = line.contains("no solution", ignoreCase = true) || line.contains("no real", ignoreCase = true)
        val text = bare(line)
        return when {
            none && roots.isEmpty() -> Judged.Fine(reached = true)
            none -> Judged.Bad(ErrorType.LOGIC, "There is a solution.")
            text == null -> words(line)
            else -> claimed(text)
        }
    }

    private fun claimed(text: String): Judged {
        val read = alternatives(text).map(::read)
        val claims = read.flatMap { (parts, _) -> parts.zipWithNext(::Claim) }
        return when {
            read.any { it.second } -> Judged.Ask(TWICE)
            read.any { it.first.size < 2 } -> Judged.Ask("What is this equal to? Write the step as an equation.")
            claims.any { (it.letters - name).isNotEmpty() } -> Judged.Ask("This line brings in a new letter. What does it stand for?")
            else -> weigh(claims)
        }
    }

    private fun weigh(claims: List<Claim>): Judged {
        // A line about numbers only, such as "4 - 3 = 1" at the end of "x = 4 - 3 = 1", must simply be true.
        val (numeric, about) = claims.partition { it.letters.isEmpty() }
        val untrue = numeric.firstOrNull { !holds(it, 0.0) }
        val solutions = about.mapNotNull { claim -> Fraction.of(claim.difference)?.let { claim to Solver.solve(it, name) } }
        val wrong =
            untrue ?: solutions
                .firstOrNull { (claim, found) ->
                    found.all || (found.roots.isEmpty() && roots.isNotEmpty()) || found.roots.any { indexAmong(roots, it.value, claim) < 0 }
                }?.first
        return when {
            wrong != null -> bad(wrong)
            solutions.size < about.size -> Judged.Ask(NOT_MATHS)
            about.isEmpty() -> Judged.Fine()
            else -> keep(about, solutions)
        }
    }

    private fun keep(
        about: List<Claim>,
        solutions: List<Pair<Claim, Roots>>,
    ): Judged {
        val here = solutions.flatMap { (claim, s) -> s.roots.map { indexAmong(roots, it.value, claim) } }.toSet()
        val solved = about.all { it.left == Expr.Var(name) && it.right.variables().isEmpty() }
        if (solved) found += here
        shrankAt = if (here.size == roots.size) null else shrankAt ?: index
        last = about
        return Judged.Fine(reached = solved)
    }

    private fun holds(
        claim: Claim,
        value: Double,
    ): Boolean {
        val left = at(claim.left, name, value) ?: return false
        val right = at(claim.right, name, value) ?: return false
        return close(left, right)
    }

    private fun keeps(claim: Claim): Boolean {
        if (claim.letters.isEmpty()) return holds(claim, 0.0)
        val fraction = Fraction.of(claim.difference) ?: return false
        val solved = Solver.solve(fraction, name)
        return !solved.all && solved.roots.isNotEmpty() && solved.roots.all { indexAmong(roots, it.value, claim) >= 0 }
    }

    private fun mended(holed: Claim): Boolean =
        roots.any { root ->
            val filled = substitute(holed.difference, name, Expr.Num(Rational.parse(root.toBigDecimal().toPlainString())!!))
            val fraction = Fraction.of(filled) ?: return@any false
            val number =
                Solver
                    .solve(fraction, unknownHole())
                    .roots
                    .singleOrNull()
                    ?.exact ?: return@any false
            val claim =
                Claim(substitute(holed.left, unknownHole(), Expr.Num(number)), substitute(holed.right, unknownHole(), Expr.Num(number)))
            keeps(claim)
        }

    private fun bad(claim: Claim) = explain(last + problem, claim, ::keeps) { holed -> runCatching { mended(holed) }.getOrDefault(false) }

    /** Named at the end: roots that vanished along the way, as when both sides are divided by the unknown. */
    override fun lost(): Pair<Int, Judged.Bad>? {
        val at = shrankAt ?: return null
        if (found.isEmpty() || complete) return null
        return at to Judged.Bad(ErrorType.INCOMPLETE, "A solution was lost here; there are ${roots.size}.")
    }
}

/** A formula being rearranged: every line must be true whenever the formula is. */
internal class FormulaTask(
    private val formula: Claim,
    private val unknown: String?,
) : Task {
    private var last = formula
    private var done = false

    override val complete get() = done

    override fun judge(line: String): Judged {
        val text = bare(line) ?: return words(line)
        val (parts, ambiguous) = read(text)
        return when {
            ambiguous -> Judged.Ask(TWICE)
            parts.size < 2 -> Judged.Ask("Write the step as an equation.")
            else -> weigh(parts.zipWithNext(::Claim))
        }
    }

    private fun weigh(claims: List<Claim>): Judged {
        val wrong = claims.firstOrNull { !follows(it) }
        if (wrong != null) return explain(listOf(last, formula), wrong, ::follows) { false }
        last = claims.first()
        done = last.left == unknown?.let(Expr::Var) && unknown !in last.right.variables()
        return Judged.Fine(done)
    }

    /** Puts the formula's value of one letter into [claim] and compares the sides at many points. */
    private fun follows(claim: Claim): Boolean {
        val letter =
            (formula.letters intersect claim.letters).sorted().firstNotNullOfOrNull { name ->
                runCatching { name to Solver.rearrange(Fraction.of(formula.difference)!!, name) }.getOrNull()
            } ?: throw MathError("it shares no letter with the formula")
        val (name, value) = letter
        val names = (claim.letters + formula.letters - name).sorted()
        val tried =
            (0 until TRIALS).mapNotNull { index ->
                val values = sample(names, index).toMutableMap()
                val top = evaluate(expression(value.top), values)
                val bottom = evaluate(expression(value.bottom), values)?.takeIf { it != 0.0 }
                if (top == null || bottom == null) return@mapNotNull null
                values[name] = top / bottom
                val left = evaluate(claim.left, values)
                val right = evaluate(claim.right, values)
                if (left == null || right == null) null else close(left, right)
            }
        if (tried.isEmpty()) throw MathError("it could not be tried with numbers")
        return tried.all { it }
    }
}

/** A sum or an expression to simplify: every part of every line must equal it. */
internal class ExpressionTask(
    private val problem: Expr,
) : Task {
    private var done = false
    private var last = problem

    override val complete get() = done

    override fun judge(line: String): Judged {
        val text = bare(line)
        val read = text?.let(::read)
        return when {
            read == null -> if ('=' in line) words(line) else Judged.Skip
            read.second -> Judged.Ask(TWICE)
            else -> weigh(read.first)
        }
    }

    private fun weigh(parts: List<Expr>): Judged {
        val differs = parts.firstOrNull { sampled(problem, it) == Sameness.DIFFERENT && !rounds(it) }
        if (differs != null) return bad(differs)
        last = parts.last()
        // Writing the question out again is not working it.
        val reached = Fraction.of(parts.last())?.value() != null || problem.variables().isNotEmpty()
        done = parts.last() != problem && (reached || asWritten(parts.last()).isNotEmpty())
        return Judged.Fine(done)
    }

    /** A decimal that is the value of a sum of numbers, rounded as far as it is written. */
    private fun rounds(part: Expr): Boolean {
        val written = asWritten(part)
        if (written.isEmpty() || problem.variables().isNotEmpty()) return false
        val given = evaluate(part, emptyMap()) ?: return false
        val truth = evaluate(problem, emptyMap()) ?: return false
        return matches(given, truth, written)
    }

    private fun bad(part: Expr): Judged.Bad {
        // Held as "expression = 0" so that a slip is looked for on the one side there is.
        val zero = Expr.Num(Rational.ZERO)
        val wrong = Claim(part, zero)
        return explain(listOf(Claim(last, zero)), wrong, { sampled(problem, it.left) == Sameness.SAME }) { holed ->
            holed.left != wrong.left && mends(holed.left)
        }
    }

    private fun mends(holed: Expr): Boolean {
        val truth = Fraction.of(problem) ?: return false
        val made = Fraction.of(holed) ?: return false
        val gap = made + -truth
        return runCatching { Solver.solve(gap, unknownHole()).roots.size == 1 }.getOrDefault(false)
    }
}

/** [expr] with every [name] replaced by [value]. */
internal fun substitute(
    expr: Expr,
    name: String,
    value: Expr,
): Expr =
    when (expr) {
        is Expr.Var -> if (expr.name == name) value else expr
        is Expr.Num, is Expr.Const -> expr
        is Expr.Neg -> Expr.Neg(substitute(expr.of, name, value))
        is Expr.Apply -> Expr.Apply(expr.func, substitute(expr.of, name, value))
        is Expr.Add -> Expr.Add(substitute(expr.left, name, value), substitute(expr.right, name, value))
        is Expr.Mul -> Expr.Mul(substitute(expr.left, name, value), substitute(expr.right, name, value))
        is Expr.Div -> Expr.Div(substitute(expr.top, name, value), substitute(expr.bottom, name, value))
        is Expr.Pow -> Expr.Pow(substitute(expr.base, name, value), substitute(expr.exponent, name, value))
    }

private fun expression(polynomial: Polynomial) = Parser.parse(polynomial.toString()).expr
