package com.gru.app.core.verification

private const val MAX_LENGTH = 400
private const val MAX_DEPTH = 40

private val TOKEN = Regex("""\d+(?:\.\d+)?|[A-Za-z]+(?:_\w+|\d+)?|π|[+\-*/^()√]|\S""")
private val NAMES = Func.entries.associateBy { it.name.lowercase() }
private val SIGNS =
    mapOf("−" to "-", "–" to "-", "×" to "*", "·" to "*", "÷" to "/", "²" to "^2", "³" to "^3", "[" to "(", "]" to ")")

private val INVERSE = Regex("""\b(sin|cos|tan)\s*(\^\s*\(?\s*[-−]\s*1\s*\)?|⁻¹)""")
private val ARC = Regex("""\barc(sin|cos|tan)""")
private val SCIENTIFIC = Regex("""(?<![A-Za-z_\d.])(\d+(?:\.\d+)?)[eE]([+\-−]?\d+)""")

// Not the "°C" or "°F" of a temperature.
private val DEGREES = Regex("""(\d+(?:\.\d+)?)\s*°(?![CF])""")

/** Forms that are one thing to a student and several tokens to the reader: sin^-1, 1.6e-19 and 30°. */
private fun school(text: String) =
    text
        .replace(INVERSE) { "a" + it.groupValues[1] }
        .replace(ARC) { "a" + it.groupValues[1] }
        .replace(SCIENTIFIC) { "(${it.groupValues[1]}*10^(${it.groupValues[2]}))" }
        .replace(DEGREES) { "((${it.groupValues[1]})*π/180)" }

/** A written expression; [ambiguous] when it can fairly be read two ways, such as 1/2x. */
data class Parsed(
    val expr: Expr,
    val ambiguous: Boolean,
)

/**
 * Reads school notation: + - * / ^ and brackets, implicit multiplication (2x, 3(x+1)), the usual functions, pi and e.
 * Letters written together are multiplied; a letter followed by digits is one name (v0).
 */
object Parser {
    fun parse(text: String): Parsed {
        if (text.length > MAX_LENGTH) throw MathError("too long to check")
        val plain = SIGNS.entries.fold(school(text)) { all, (from, to) -> all.replace(from, to) }
        val reading = Reading(TOKEN.findAll(plain).flatMap { split(it.value) }.toList())
        val expr = reading.sum()
        reading.end()
        return Parsed(expr, reading.ambiguous)
    }

    /** "2ab" is 2, a, b; "sinx" is sin, x. */
    private fun split(word: String): Sequence<String> {
        val letters = word.all { it.isLetter() } && word != "π" && word != "pi"
        if (!letters || word in NAMES) return sequenceOf(word)
        val name = (NAMES.keys + "pi").firstOrNull(word::startsWith) ?: word.take(1)
        return sequenceOf(name) + if (name.length < word.length) split(word.drop(name.length)) else emptySequence()
    }

    private class Reading(
        private val tokens: List<String>,
    ) {
        private var at = 0
        private var depth = 0
        var ambiguous = false

        private val next get() = tokens.getOrNull(at)

        fun end() {
            if (next != null) throw MathError("cannot read '$next'")
        }

        fun sum(): Expr {
            var result = product()
            while (next == "+" || next == "-") {
                val minus = tokens[at++] == "-"
                val term = product()
                result = Expr.Add(result, if (minus) Expr.Neg(term) else term)
            }
            return result
        }

        private fun product(): Expr {
            var result = signed()
            var divided = false
            while (true) {
                result =
                    when {
                        next == "*" -> Expr.Mul(result, signed(skip = 1))
                        next == "/" -> Expr.Div(result, signed(skip = 1)).also { divided = true }
                        startsValue() -> Expr.Mul(result, power()).also { ambiguous = ambiguous || divided }
                        else -> return result
                    }
            }
        }

        private fun startsValue(): Boolean {
            val token = next ?: return false
            return token == "(" || token == "√" || token == "π" || token.first().isLetterOrDigit()
        }

        private fun signed(skip: Int = 0): Expr {
            at += skip
            if (++depth > MAX_DEPTH) throw MathError("too deeply nested")
            val result =
                when (next) {
                    "-" -> Expr.Neg(signed(skip = 1))
                    "+" -> signed(skip = 1)
                    else -> power()
                }
            depth--
            return result
        }

        private fun power(): Expr {
            val base = value()
            return if (next == "^") Expr.Pow(base, signed(skip = 1)) else base
        }

        private fun value(): Expr {
            val token = next ?: throw MathError("something is missing")
            at++
            val func = NAMES[token]
            return when {
                token == "(" -> bracketed()
                token == "√" -> Expr.Apply(Func.SQRT, power())
                token == "π" || token == "pi" -> Expr.Const("pi", Math.PI)
                token == "e" -> Expr.Const("e", Math.E)
                func != null -> applied(func)
                token.first().isDigit() -> Expr.Num(Rational.parse(token) ?: throw MathError("bad number"))
                token.first().isLetter() -> Expr.Var(token)
                else -> throw MathError("cannot read '$token'")
            }
        }

        private fun bracketed(): Expr {
            if (++depth > MAX_DEPTH) throw MathError("too deeply nested")
            val inside = sum()
            if (next != ")") throw MathError("a bracket is not closed")
            at++
            depth--
            return inside
        }

        /** sin(x), sin^2 x and sin 2x. */
        private fun applied(func: Func): Expr {
            val raised = if (next == "^") signed(skip = 1) else null
            var argument = if (next == "(") value() else power()
            while (argument is Expr.Num && next?.first()?.isLetter() == true && next !in NAMES) {
                argument = Expr.Mul(argument, power())
            }
            val result = Expr.Apply(func, argument)
            return if (raised == null) result else Expr.Pow(result, raised)
        }
    }
}
