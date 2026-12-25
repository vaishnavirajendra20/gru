package com.gru.app.core.verification

/**
 * Dimensional analysis of a formula (plan T6.5.1): [units] gives the unit of each letter. Returns null when both
 * sides are the same kind of quantity, otherwise what is wrong.
 */
fun dimensionMismatch(
    formula: String,
    units: Map<String, String>,
): String? {
    val letters =
        units.mapValues { (name, unit) -> Units.parse(unit)?.dimension ?: throw MathError("unknown unit for $name") }
    val sides = formula.split('=')
    if (sides.size != 2) throw MathError("not one equation")
    return try {
        val left = dimensionOf(Parser.parse(sides[0]).expr, letters)
        val right = dimensionOf(Parser.parse(sides[1]).expr, letters)
        if (left == right) null else "The left side is $left but the right side is $right."
    } catch (e: Mismatch) {
        e.message
    }
}

private fun dimensionOf(
    expr: Expr,
    letters: Map<String, Dimension>,
): Dimension {
    fun of(part: Expr) = dimensionOf(part, letters)
    return when (expr) {
        is Expr.Num, is Expr.Const -> Dimension()
        is Expr.Var -> letters[expr.name] ?: throw MathError("no unit given for ${expr.name}")
        is Expr.Neg -> of(expr.of)
        is Expr.Add -> same(of(expr.left), of(expr.right))
        is Expr.Mul -> of(expr.left) * of(expr.right)
        is Expr.Div -> of(expr.top) / of(expr.bottom)
        is Expr.Pow -> raised(of(expr.base), expr.exponent)
        is Expr.Apply -> applied(expr.func, of(expr.of))
    }
}

private fun applied(
    func: Func,
    of: Dimension,
): Dimension = if (func == Func.SQRT) halved(of) else same(of, Dimension())

private class Mismatch(
    message: String,
) : Exception(message)

private fun same(
    a: Dimension,
    b: Dimension,
): Dimension = if (a == b) a else throw Mismatch("$a cannot be added to, or taken as equal to, $b.")

private fun raised(
    base: Dimension,
    exponent: Expr,
): Dimension {
    if (base == Dimension()) return base
    val times = Fraction.of(exponent)?.value()?.takeIf { it.isWhole } ?: throw MathError("a unit needs a whole power")
    return base.pow(times.top.toInt())
}

private fun halved(of: Dimension): Dimension {
    if (of.powers.any { it % 2 != 0 }) throw Mismatch("The square root of $of is not a unit.")
    return Dimension(of.powers.map { it / 2 })
}
