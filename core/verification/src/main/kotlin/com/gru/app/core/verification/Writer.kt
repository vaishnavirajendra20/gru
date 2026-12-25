package com.gru.app.core.verification

private const val SUM = 1
private const val PRODUCT = 2
private const val POWER = 3
private const val VALUE = 4

/** Writes an expression back in school notation, with no more brackets than it needs. */
object Writer {
    fun write(expr: Expr): String = write(tidy(expr), SUM)

    private fun write(
        expr: Expr,
        needed: Int,
    ): String {
        val (text, binds) =
            when (expr) {
                is Expr.Num -> expr.value.toString() to if (expr.value.sign < 0 || !expr.value.isWhole) SUM else VALUE
                is Expr.Var -> expr.name to VALUE
                is Expr.Const -> expr.name to VALUE
                is Expr.Neg -> "-${write(expr.of, PRODUCT)}" to SUM
                is Expr.Add -> added(expr) to SUM
                is Expr.Mul -> "${write(expr.left, PRODUCT)}*${write(expr.right, PRODUCT)}" to PRODUCT
                is Expr.Div -> "${write(expr.top, PRODUCT)}/${write(expr.bottom, POWER)}" to PRODUCT
                is Expr.Pow -> "${write(expr.base, VALUE)}^${write(expr.exponent, VALUE)}" to POWER
                is Expr.Apply -> "${expr.func.name.lowercase()}(${write(expr.of, SUM)})" to VALUE
            }
        return if (binds < needed) "($text)" else text
    }

    private fun added(expr: Expr.Add): String {
        val right = expr.right
        return if (right is Expr.Neg) {
            "${write(expr.left, SUM)} - ${write(right.of, PRODUCT)}"
        } else {
            "${write(expr.left, SUM)} + ${write(right, SUM)}"
        }
    }

    /** Drops the zeros and ones that differentiating leaves behind. */
    private fun tidy(expr: Expr): Expr {
        Fraction.of(expr)?.value()?.let { return Expr.Num(it) }
        return when (expr) {
            is Expr.Add -> pair(tidy(expr.left), tidy(expr.right), Rational.ZERO, Expr::Add)
            is Expr.Mul -> product(tidy(expr.left), tidy(expr.right))
            is Expr.Div -> Expr.Div(tidy(expr.top), tidy(expr.bottom))
            is Expr.Pow -> tidy(expr.exponent).let { if (it == ONE) tidy(expr.base) else Expr.Pow(tidy(expr.base), it) }
            is Expr.Neg -> Expr.Neg(tidy(expr.of))
            is Expr.Apply -> Expr.Apply(expr.func, tidy(expr.of))
            is Expr.Num, is Expr.Var, is Expr.Const -> expr
        }
    }

    private val ONE = Expr.Num(Rational.ONE)

    private fun product(
        left: Expr,
        right: Expr,
    ): Expr {
        val zero = Expr.Num(Rational.ZERO)
        return if (left == zero || right == zero) zero else pair(left, right, Rational.ONE, Expr::Mul)
    }

    private fun pair(
        left: Expr,
        right: Expr,
        nothing: Rational,
        join: (Expr, Expr) -> Expr,
    ): Expr =
        when (Expr.Num(nothing)) {
            left -> right
            right -> left
            else -> join(left, right)
        }
}
