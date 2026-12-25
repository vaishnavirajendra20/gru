package com.gru.app.core.verification

import com.gru.app.core.model.ErrorType

/** The terms added together in [expr], with their signs. */
internal fun terms(expr: Expr): List<Expr> =
    when (expr) {
        is Expr.Add -> terms(expr.left) + terms(expr.right)
        is Expr.Neg -> terms(expr.of).map { if (it is Expr.Neg) it.of else Expr.Neg(it) }
        else -> listOf(expr)
    }

private fun added(terms: List<Expr>): Expr = terms.reduceOrNull(Expr::Add) ?: Expr.Num(Rational.ZERO)

/** Every way of writing [expr] with one of its parts swapped for what [change] makes of it. */
private fun swaps(
    expr: Expr,
    change: (Expr) -> List<Expr>,
): List<Expr> {
    val here = change(expr)
    val below =
        when (expr) {
            is Expr.Add -> {
                swaps(expr.left, change).map { Expr.Add(it, expr.right) } +
                    swaps(expr.right, change).map { Expr.Add(expr.left, it) }
            }

            is Expr.Mul -> {
                swaps(expr.left, change).map { Expr.Mul(it, expr.right) } +
                    swaps(expr.right, change).map { Expr.Mul(expr.left, it) }
            }

            is Expr.Div -> {
                swaps(expr.top, change).map { Expr.Div(it, expr.bottom) } +
                    swaps(expr.bottom, change).map { Expr.Div(expr.top, it) }
            }

            is Expr.Pow -> {
                swaps(expr.base, change).map { Expr.Pow(it, expr.exponent) }
            }

            is Expr.Neg -> {
                swaps(expr.of, change).map(Expr::Neg)
            }

            is Expr.Apply -> {
                swaps(expr.of, change).map { Expr.Apply(expr.func, it) }
            }

            is Expr.Num, is Expr.Var, is Expr.Const -> {
                emptyList()
            }
        }
    return here + below
}

/** a(b + c) written as ab + c, and (a + b)^2 as a^2 + b^2. */
private fun halfDistributed(expr: Expr): List<Expr> =
    when {
        expr is Expr.Mul && terms(expr.right).size > 1 -> {
            terms(expr.right).let { listOf(added(listOf(Expr.Mul(expr.left, it.first())) + it.drop(1))) }
        }

        expr is Expr.Pow && terms(expr.base).size > 1 -> {
            listOf(added(terms(expr.base).map { Expr.Pow(it, expr.exponent) }))
        }

        else -> {
            emptyList()
        }
    }

/** (a + b)/c with one term of the sum left as it was, or with a term struck out against the bottom. */
private fun halfCancelled(expr: Expr): List<Expr> {
    if (expr !is Expr.Div) return emptyList()
    val top = terms(expr.top)
    if (top.size < 2) return emptyList()
    return top.indices.flatMap { keep ->
        val others = top.filterIndexed { i, _ -> i != keep }
        listOf(added(listOf(Expr.Div(added(others), expr.bottom), top[keep])), top[keep], added(others))
    }
}

/**
 * Names the slip that turned [before] into [after] (plan T6.4.2). [right] says whether a candidate line would have
 * been correct. The likeliest named slip wins; a line that one changed number would mend is an arithmetic slip.
 */
internal fun classify(
    before: List<Claim>,
    after: Claim,
    right: (Claim) -> Boolean,
    mends: (Claim) -> Boolean,
): ErrorType {
    fun matchesAny(candidate: Claim) =
        sampled(candidate.left, after.left) == Sameness.SAME && sampled(candidate.right, after.right) == Sameness.SAME

    fun slipped(change: (Expr) -> List<Expr>) =
        before.any { claim ->
            swaps(claim.left, change).any { matchesAny(Claim(it, claim.right)) } ||
                swaps(claim.right, change).any { matchesAny(Claim(claim.left, it)) }
        }
    val flipped =
        listOf(after.left to true, after.right to false).any { (side, isLeft) ->
            val parts = terms(side)
            parts.indices.any { turned ->
                val changed = added(parts.mapIndexed { i, term -> if (i == turned) Expr.Neg(term) else term })
                right(if (isLeft) Claim(changed, after.right) else Claim(after.left, changed))
            }
        }
    return when {
        slipped(::halfDistributed) -> ErrorType.DISTRIBUTION
        flipped -> ErrorType.SIGN
        slipped(::halfCancelled) -> ErrorType.CANCELLATION
        mends(after) -> ErrorType.ARITHMETIC
        else -> ErrorType.LOGIC
    }
}

/** Every copy of [claim] with one number replaced by the letter [hole]. */
internal fun holed(
    claim: Claim,
    hole: String,
): List<Claim> {
    val change = { e: Expr -> if (e is Expr.Num) listOf(Expr.Var(hole)) else emptyList() }
    return swaps(claim.left, change).map { Claim(it, claim.right) } + swaps(claim.right, change).map { Claim(claim.left, it) }
}
