package com.gru.app.core.verification

import com.gru.app.core.model.ErrorType

private val TERM = Regex("""d/d[a-z]\s+(?:of\s+)?(.+?)\s+(?:is|=)\s+(.+)""", RegexOption.IGNORE_CASE)
private val NAMED = Regex("""^\s*(?:[a-z]'\([a-z]\)|dy/d[a-z]|y')\s*=\s*""", RegexOption.IGNORE_CASE)
private val AT_POINT = Regex("""at\s+[a-z]\s*=\s*(-?[\d./]+)\s*(?::|the value is|,)\s*(.+)""", RegexOption.IGNORE_CASE)
private val ANTI = Regex("""^\s*(?:anti-?derivative|integral|F\([a-z]\))\s*(?:is|:|=)\s*""", RegexOption.IGNORE_CASE)
private val RESULT = Regex("""^\s*(?:result|answer|area|total)?\s*=\s*""", RegexOption.IGNORE_CASE)

private fun expr(text: String): Expr {
    val read = Parser.parse(text.trim().trimEnd('.').removeSuffix("+ C"))
    if (read.ambiguous) throw MathError("add brackets to say what is divided")
    return read.expr
}

private fun wrongRule(why: String) = Judged.Bad(ErrorType.WRONG_FORMULA, why)

/** A derivative: a line may give the rule for one term or the whole answer. */
internal class DerivativeTask(
    private val problem: Expr,
    private val by: String,
) : Task {
    private val truth = Calculus.derivative(problem, by)
    private var done = false

    override val complete get() = done

    override fun judge(line: String): Judged {
        TERM.find(line)?.let {
            val (of, gave) = it.destructured
            return if (sampled(Calculus.derivative(expr(of), by), expr(gave)) == Sameness.DIFFERENT) {
                wrongRule("This is not the derivative of that term.")
            } else {
                Judged.Fine()
            }
        }
        val written = line.replace(NAMED, "")
        val text = bare(written) ?: return Judged.Skip
        if (sampled(truth, expr(text.substringAfterLast('='))) == Sameness.DIFFERENT) {
            return wrongRule("This is not the derivative.")
        }
        done = true
        return Judged.Fine(reached = true)
    }
}

/** A definite or indefinite integral: the antiderivative, its values at the ends and the result are each checked. */
internal class IntegralTask(
    args: Map<String, String>,
) : Task {
    private val by = args["variable"] ?: "x"
    private val problem = expr(args.getValue("expression"))
    private val whole = Calculus.antiderivative(problem, by)
    private val from = args["from"]?.let { Fraction.of(expr(it))?.value() }
    private val to = args["to"]?.let { Fraction.of(expr(it))?.value() }
    private var done = false

    override val complete get() = done

    private fun value(point: Rational) =
        whole.by(by).entries.fold(Rational.ZERO) { sum, (power, c) -> sum + c.value()!! * point.pow(power) }

    override fun judge(line: String): Judged {
        AT_POINT.find(line)?.let {
            val (point, given) = it.destructured
            val where = Rational.parse(point.trimEnd(':', ',')) ?: throw MathError("not a number")
            return number(given, value(where), "This is not the value of the antiderivative there.")
        }
        if (ANTI.containsMatchIn(line)) return antiderivative(line.replace(ANTI, ""))
        val result = RESULT.find(line)
        return when {
            result != null && from != null && to != null -> {
                number(line.substring(result.range.last + 1), value(to) - value(from), "This is not the area between the limits.")
                    .also { done = done || it is Judged.Fine }
            }

            bare(line) == null -> {
                Judged.Skip
            }

            from == null -> {
                antiderivative(line)
            }

            else -> {
                Judged.Skip
            }
        }
    }

    private fun antiderivative(written: String): Judged {
        val text = bare(written) ?: return Judged.Skip
        val back = Calculus.derivative(expr(text), by)
        if (sampled(back, problem) == Sameness.DIFFERENT) return wrongRule("Differentiating this does not give the integrand back.")
        if (from == null) done = true
        return Judged.Fine(from == null)
    }

    private fun number(
        given: String,
        truth: Rational,
        why: String,
    ): Judged {
        val text = bare(given) ?: return Judged.Skip
        val value = evaluate(expr(text.substringAfterLast('='))) ?: throw MathError("not a number")
        return if (matches(value, truth.toDouble(), text)) Judged.Fine() else Judged.Bad(ErrorType.ARITHMETIC, why)
    }
}
