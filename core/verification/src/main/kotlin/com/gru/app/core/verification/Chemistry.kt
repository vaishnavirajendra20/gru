package com.gru.app.core.verification

import java.math.BigDecimal
import java.math.RoundingMode

private const val LONGEST = 200
private const val MOST_SPECIES = 12
private const val DEEPEST = 5
private const val CHARGE = "charge"
private const val MASS_PLACES = 2

private val PIECE = Regex("""([A-Z][a-z]?)(\d{0,4})|([(\[])|([)\]])(\d{0,4})""")
private val CHARGE_AT_END = Regex("""\^(\d*)([+-])$""")
private val STATE = Regex("""\((?:s|l|g|aq)\)""")
private val ARROW = Regex("""\s*(?:->|→|⇌|<=>|=>|=)\s*""")
private val PLUS = Regex("""\s+\+\s+""")
private val COEFFICIENT = Regex("""^(\d{1,4})\s*(.+)$""")
private val HYDRATE = Regex("""[·•*]|\.(?=\d*[A-Z])""")
private val SUBSCRIPTS = "₀₁₂₃₄₅₆₇₈₉".toList()
private val SUPERSCRIPTS = "⁰¹²³⁴⁵⁶⁷⁸⁹".toList()

/** How many of each element a formula holds, and its charge under "charge". */
typealias Atoms = Map<String, Int>

/** Subscript and superscript figures written out, a raised charge as "^2+". */
private fun plain(text: String): String {
    val raised = Regex("""([⁰¹²³⁴⁵⁶⁷⁸⁹]*)([⁺⁻])""")
    val charged = raised.replace(text) { "^" + it.value.replace('⁺', '+').replace('⁻', '-') }
    return charged
        .map { c ->
            when (c) {
                in SUBSCRIPTS -> '0' + SUBSCRIPTS.indexOf(c)
                in SUPERSCRIPTS -> '0' + SUPERSCRIPTS.indexOf(c)
                '−' -> '-'
                else -> c
            }
        }.joinToString("")
}

private fun count(digits: String) = digits.ifEmpty { "1" }.toInt()

/** The elements of one formula with no charge and no dot, such as "Ca(OH)2"; null when it is not one. */
private fun group(formula: String): MutableMap<String, Int>? {
    val open = ArrayDeque(listOf(mutableMapOf<String, Int>()))
    var end = 0
    var good = formula.isNotEmpty()
    for (match in PIECE.findAll(formula)) {
        good = good && match.range.first == end && take(match, open)
        end = match.range.last + 1
        if (!good) break
    }
    return open.first().takeIf { good && end == formula.length && open.size == 1 }
}

/** Puts one element or bracket into [open], the brackets not yet closed; false when it does not belong. */
private fun take(
    match: MatchResult,
    open: ArrayDeque<MutableMap<String, Int>>,
): Boolean {
    val (element, number, opened, closed, times) = match.destructured
    var belongs = true
    when {
        element.isNotEmpty() -> {
            belongs = element in ATOMIC_WEIGHTS
            open.last().merge(element, count(number), Int::plus)
        }

        opened.isNotEmpty() -> {
            belongs = open.size <= DEEPEST
            open.add(mutableMapOf())
        }

        closed.isNotEmpty() && open.size > 1 -> {
            val inside = open.removeLast()
            inside.forEach { (name, n) -> open.last().merge(name, n * count(times), Int::plus) }
        }

        else -> {
            belongs = false
        }
    }
    return belongs
}

/** The atoms of "CuSO4·5H2O", "SO4^2-" or "e-"; null when it is not a formula. */
fun atoms(written: String): Atoms? {
    var text = plain(written.take(LONGEST)).replace(STATE, "").replace(" ", "")
    if (text == "e-" || text == "e^-") return mapOf(CHARGE to -1)
    val charge = CHARGE_AT_END.find(text)
    if (charge != null) text = text.removeRange(charge.range)
    val total = mutableMapOf<String, Int>()
    for (part in text.split(HYDRATE)) {
        val times = COEFFICIENT.find(part)
        val inside = group(times?.groupValues?.get(2) ?: part) ?: return null
        inside.forEach { (name, n) -> total.merge(name, n * count(times?.groupValues?.get(1).orEmpty()), Int::plus) }
    }
    if (charge != null) total[CHARGE] = count(charge.groupValues[1]) * if (charge.groupValues[2] == "-") -1 else 1
    return total
}

/** Grams per mole, to two decimals; null when [formula] is not one, or holds an element with no standard weight. */
fun molarMass(formula: String): String? {
    val held = atoms(formula)?.filterKeys { it != CHARGE }?.takeIf { it.isNotEmpty() } ?: return null
    return held.entries
        .fold(BigDecimal.ZERO) { sum, (element, n) -> sum + BigDecimal(ATOMIC_WEIGHTS.getValue(element)) * BigDecimal(n) }
        .setScale(MASS_PLACES, RoundingMode.HALF_UP)
        .toPlainString()
}

/** One side or the other of a reaction, each species with the number written before it. */
data class Species(
    val formula: String,
    val coefficient: Int,
    val atoms: Atoms,
    val product: Boolean,
) {
    val key get() = formula.replace(STATE, "").replace(" ", "")
}

/** The species of "2H2 + O2 -> 2H2O", or null when it cannot be read as a reaction. */
fun reaction(written: String): List<Species>? {
    val sides = written.take(LONGEST).split(ARROW)
    if (sides.size != 2) return null
    val all =
        sides.flatMapIndexed { side, text ->
            plain(text).trim().trimEnd('.').split(PLUS).map { term ->
                val counted = COEFFICIENT.find(term.trim())
                val formula = counted?.groupValues?.get(2) ?: term.trim()
                val atoms = atoms(formula) ?: return null
                Species(formula, count(counted?.groupValues?.get(1).orEmpty()), atoms, side == 1)
            }
        }
    return all.takeIf { it.size <= MOST_SPECIES }
}

/** What does not come out even with the numbers as written: element names, or "charge". */
fun uneven(species: List<Species>): List<String> {
    val names = species.flatMap { it.atoms.keys }.distinct()
    return names.filter { name ->
        species.sumOf { (it.atoms[name] ?: 0) * it.coefficient * if (it.product) -1 else 1 } != 0
    }
}

/**
 * The smallest whole numbers that balance [species], in their order; null when there is no such set or more than one
 * independent way, so nothing is claimed.
 */
fun balance(species: List<Species>): List<Int>? {
    val names = species.flatMap { it.atoms.keys }.distinct()
    val rows =
        names.map { name ->
            species.map { Rational.of(((it.atoms[name] ?: 0) * if (it.product) -1 else 1).toLong()) }.toMutableList()
        }
    val solution = onlySolution(rows.toMutableList(), species.size) ?: return null
    return whole(solution)?.takeIf { all -> all.all { it > 0 } }
}

/** The one direction that satisfies every row as zero, with its free value set to 1. */
private fun onlySolution(
    rows: MutableList<MutableList<Rational>>,
    width: Int,
): List<Rational>? {
    val pivots = mutableListOf<Int>()
    for (column in 0 until width) {
        val at = (pivots.size until rows.size).firstOrNull { !rows[it][column].isZero } ?: continue
        rows[at] = rows[pivots.size].also { rows[pivots.size] = rows[at] }
        val lead = rows[pivots.size][column]
        val scaled = rows[pivots.size].map { it / lead }.toMutableList()
        rows[pivots.size] = scaled
        for (other in rows.indices.filter { it != pivots.size }) {
            val factor = rows[other][column]
            rows[other] = rows[other].indices.map { rows[other][it] - factor * scaled[it] }.toMutableList()
        }
        pivots += column
    }
    val free = (0 until width).filterNot { it in pivots }.singleOrNull() ?: return null
    return (0 until width).map { column ->
        if (column == free) Rational.of(1) else -rows[pivots.indexOf(column)][free]
    }
}

private fun whole(values: List<Rational>): List<Int>? {
    val scale = values.fold(java.math.BigInteger.ONE) { all, v -> all * v.bottom / all.gcd(v.bottom) }
    val numbers = values.map { it.top * (scale / it.bottom) }
    val common = numbers.fold(java.math.BigInteger.ZERO) { all, n -> all.gcd(n) }
    if (common.signum() == 0) return null
    return numbers.map { (it / common).toInt() }
}

/** The reaction with [coefficients] in front, ones left out. */
fun written(
    species: List<Species>,
    coefficients: List<Int>,
): String =
    species
        .zip(coefficients)
        .partition { !it.first.product }
        .toList()
        .joinToString(" → ") { side ->
            side.joinToString(" + ") { (one, n) -> (if (n == 1) "" else "$n ") + one.formula }
        }
