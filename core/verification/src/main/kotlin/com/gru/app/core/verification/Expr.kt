package com.gru.app.core.verification

/** The functions read; angles are in radians. */
enum class Func {
    SQRT,
    SIN,
    COS,
    TAN,
    ASIN,
    ACOS,
    ATAN,
    LN,
    LOG,
    EXP,
    ABS,
}

sealed interface Expr {
    data class Num(
        val value: Rational,
    ) : Expr

    data class Var(
        val name: String,
    ) : Expr

    /** pi or e. */
    data class Const(
        val name: String,
        val value: Double,
    ) : Expr

    data class Add(
        val left: Expr,
        val right: Expr,
    ) : Expr

    data class Mul(
        val left: Expr,
        val right: Expr,
    ) : Expr

    data class Div(
        val top: Expr,
        val bottom: Expr,
    ) : Expr

    data class Pow(
        val base: Expr,
        val exponent: Expr,
    ) : Expr

    data class Neg(
        val of: Expr,
    ) : Expr

    data class Apply(
        val func: Func,
        val of: Expr,
    ) : Expr
}

fun Expr.parts(): List<Expr> =
    when (this) {
        is Expr.Add -> listOf(left, right)
        is Expr.Mul -> listOf(left, right)
        is Expr.Div -> listOf(top, bottom)
        is Expr.Pow -> listOf(base, exponent)
        is Expr.Neg -> listOf(of)
        is Expr.Apply -> listOf(of)
        is Expr.Num, is Expr.Var, is Expr.Const -> emptyList()
    }

fun Expr.variables(): Set<String> = if (this is Expr.Var) setOf(name) else parts().flatMap { it.variables() }.toSet()
