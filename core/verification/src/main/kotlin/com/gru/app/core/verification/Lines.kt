package com.gru.app.core.verification

private const val ROUNDING = 0.5
private const val TEN = 10.0

/** One claim "left = right" of a written line. */
internal data class Claim(
    val left: Expr,
    val right: Expr,
) {
    val difference: Expr get() = Expr.Add(left, Expr.Neg(right))
    val letters get() = left.variables() + right.variables()
}

/** The sides of [text] split at "=", each read; [ambiguous] when any can be read two ways. */
internal fun sides(text: String): Pair<List<Expr>, Boolean> {
    val read = text.split('=').map { Parser.parse(it) }
    return read.map { it.expr } to read.any { it.ambiguous }
}

private val LISTED = Regex("""^\s*([A-Za-z])\s*=\s*([-−]?[\d./]+)\s*(?:,|and)\s*(?:\1\s*=\s*)?([-−]?[\d./]+)\s*$""")

/** The alternatives of a line such as "x = -8 or x = -4" or "x = ±2". */
internal fun alternatives(line: String): List<String> =
    line
        .replace(LISTED) {
            val (name, first, second) = it.destructured
            "$name = $first or $name = $second"
        }.split(Regex("""\s+or\s+""", RegexOption.IGNORE_CASE))
        .flatMap { part -> if ('±' in part) listOf(part.replace("±", "+"), part.replace("±", "-")) else listOf(part) }

/**
 * A line without the words that only say what is being done, such as "Factorise:" or "so". Null when what is left
 * is not maths.
 */
internal fun bare(line: String): String? {
    var text = line.trim().trimEnd('.')
    text = text.replace(Regex("""^[A-Za-z][A-Za-z ]*:\s*"""), "")
    text = text.replace(Regex("""^(?:so|then|therefore|hence|and|⇒|=>|∴)[\s,]*""", RegexOption.IGNORE_CASE), "")
    text = text.replace(Regex("""^=\s*"""), "")
    return text.takeIf { it.isNotBlank() && alternatives(it).all(::isMaths) }
}

/** The value of [expr] with letters given, or null where there is none. */
internal fun at(
    expr: Expr,
    name: String,
    value: Double,
) = evaluate(expr, mapOf(name to value))

/** Whether [given], as written, is [truth] or a correct rounding of it. */
internal fun matches(
    given: Double,
    truth: Double,
    written: String,
): Boolean {
    if (close(given, truth)) return true
    val places =
        Regex("""-?\d+\.(\d+)\s*$""")
            .find(written)
            ?.groupValues
            ?.get(1)
            ?.length ?: return false
    return kotlin.math.abs(given - truth) <= ROUNDING * Math.pow(TEN, -places.toDouble())
}
