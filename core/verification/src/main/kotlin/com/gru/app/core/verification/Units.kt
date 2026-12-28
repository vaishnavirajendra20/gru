package com.gru.app.core.verification

private const val BASES = 7
private const val LENGTH = 0
private const val MASS = 1
private const val TIME = 2
private const val CURRENT = 3
private const val TEMPERATURE = 4
private const val AMOUNT = 5
private const val LIGHT = 6
private const val CELSIUS_ZERO = 273.15
private const val MAX_UNIT = 40

/** Powers of the seven SI base units: m, kg, s, A, K, mol, cd. */
data class Dimension(
    val powers: List<Int> = List(BASES) { 0 },
) {
    operator fun times(other: Dimension) = Dimension(powers.zip(other.powers) { a, b -> a + b })

    operator fun div(other: Dimension) = Dimension(powers.zip(other.powers) { a, b -> a - b })

    fun pow(times: Int) = Dimension(powers.map { it * times })

    /** "a speed (m/s)" or, for one with no school name, "kg m/s^3". */
    override fun toString(): String {
        val base = listOf("m", "kg", "s", "A", "K", "mol", "cd")

        fun written(sign: Int) =
            powers
                .mapIndexedNotNull { i, p -> if (p * sign > 0) base[i] + if (p * sign > 1) "^${p * sign}" else "" else null }
                .joinToString(" ")
        val top = written(1).ifEmpty { "1" }
        val bottom = written(-1)
        val symbols = if (bottom.isEmpty()) top else "$top/$bottom"
        val name = NAMES[this]
        return if (name == null) symbols else "$name ($symbols)"
    }
}

private fun dimension(vararg powers: Pair<Int, Int>) =
    Dimension(MutableList(BASES) { 0 }.apply { powers.forEach { (i, p) -> this[i] = p } })

private val NONE = Dimension()
private val METRE = dimension(LENGTH to 1)
private val KILOGRAM = dimension(MASS to 1)
private val SECOND = dimension(TIME to 1)
private val AMPERE = dimension(CURRENT to 1)
private val SPEED = dimension(LENGTH to 1, TIME to -1)
private val ACCELERATION = dimension(LENGTH to 1, TIME to -2)
private val FORCE = dimension(MASS to 1, LENGTH to 1, TIME to -2)
private val ENERGY = dimension(MASS to 1, LENGTH to 2, TIME to -2)
private val POWER = dimension(MASS to 1, LENGTH to 2, TIME to -3)
private val PRESSURE = dimension(MASS to 1, LENGTH to -1, TIME to -2)
private val CHARGE = dimension(CURRENT to 1, TIME to 1)
private val VOLTAGE = POWER / AMPERE
private val VOLUME = dimension(LENGTH to 3)

private val NAMES =
    mapOf(
        NONE to "a plain number",
        METRE to "a length",
        KILOGRAM to "a mass",
        SECOND to "a time",
        AMPERE to "a current",
        SPEED to "a speed",
        ACCELERATION to "an acceleration",
        FORCE to "a force",
        ENERGY to "an energy",
        POWER to "a power",
        PRESSURE to "a pressure",
        CHARGE to "a charge",
        VOLTAGE to "a voltage",
        VOLUME to "a volume",
        dimension(TIME to -1) to "a frequency",
        dimension(AMOUNT to 1) to "an amount of substance",
        dimension(TEMPERATURE to 1) to "a temperature",
    )

/** One unit in SI: a value of 1 is [factor] base units, after adding [offset] (only degrees Celsius). */
data class Measure(
    val factor: Double,
    val dimension: Dimension,
    val offset: Double = 0.0,
)

private val PLAIN =
    mapOf(
        "m" to Measure(1.0, METRE),
        "g" to Measure(1e-3, KILOGRAM),
        "s" to Measure(1.0, SECOND),
        "A" to Measure(1.0, AMPERE),
        "K" to Measure(1.0, dimension(TEMPERATURE to 1)),
        "mol" to Measure(1.0, dimension(AMOUNT to 1)),
        "cd" to Measure(1.0, dimension(LIGHT to 1)),
        "N" to Measure(1.0, FORCE),
        "J" to Measure(1.0, ENERGY),
        "W" to Measure(1.0, POWER),
        "Pa" to Measure(1.0, PRESSURE),
        "Hz" to Measure(1.0, dimension(TIME to -1)),
        "C" to Measure(1.0, CHARGE),
        "V" to Measure(1.0, VOLTAGE),
        "Ω" to Measure(1.0, VOLTAGE / AMPERE),
        "ohm" to Measure(1.0, VOLTAGE / AMPERE),
        "F" to Measure(1.0, CHARGE / VOLTAGE),
        "T" to Measure(1.0, dimension(MASS to 1, TIME to -2, CURRENT to -1)),
        "L" to Measure(1e-3, VOLUME),
        "l" to Measure(1e-3, VOLUME),
        "M" to Measure(1e3, dimension(AMOUNT to 1) / VOLUME),
        "eV" to Measure(1.602176634e-19, ENERGY),
        "min" to Measure(60.0, SECOND),
        "h" to Measure(3600.0, SECOND),
        "day" to Measure(86_400.0, SECOND),
        "atm" to Measure(101_325.0, PRESSURE),
        "bar" to Measure(1e5, PRESSURE),
        "t" to Measure(1e3, KILOGRAM),
        "°C" to Measure(1.0, dimension(TEMPERATURE to 1), CELSIUS_ZERO),
    )

private val PREFIXES =
    mapOf("p" to 1e-12, "n" to 1e-9, "µ" to 1e-6, "u" to 1e-6, "m" to 1e-3, "c" to 1e-2, "d" to 0.1, "k" to 1e3, "M" to 1e6, "G" to 1e9)

// Units that take no prefix in school use.
private val UNPREFIXED = setOf("min", "h", "day", "atm", "t", "°C")

private fun named(symbol: String): Measure? =
    PLAIN[symbol] ?: PREFIXES[symbol.take(1)]?.let { factor ->
        val rest = symbol.drop(1)
        PLAIN[rest]?.takeIf { rest !in UNPREFIXED }?.let { Measure(it.factor * factor, it.dimension) }
    }

private val PART = Regex("""^([A-Za-zµΩ°]+)(?:\^?(-?\d))?$""")

private val METRES_PER_SECOND = Regex("""^ms\^?-([12])$""")

/** The unit words a student writes out, as their symbols: "metres per second" is m/s. */
private val SPELLED =
    listOf(
        "kilomet(re|er)s?" to "km",
        "centimet(re|er)s?" to "cm",
        "millimet(re|er)s?" to "mm",
        "met(re|er)s?" to "m",
        "seconds?|secs?" to "s",
        "kilograms?|kgs" to "kg",
        "grams?" to "g",
        "newtons?" to "N",
        "joules?" to "J",
        "watts?" to "W",
        "volts?" to "V",
        "amps?|amperes?" to "A",
        "hertz" to "Hz",
        "pascals?" to "Pa",
        "coulombs?" to "C",
    ).map { (word, symbol) -> Regex("\\b($word)\\b", RegexOption.IGNORE_CASE) to symbol }

private fun spelled(written: String) =
    SPELLED
        .fold(written) { all, (word, symbol) -> all.replace(word, symbol) }
        .replace(Regex("""\s*\bper\s+""", RegexOption.IGNORE_CASE), "/")

object Units {
    /** "m/s^2", "kg m s^-2", "J/(kg K)", "N·m" and "m s⁻¹"; null when any part is not a unit. */
    fun parse(written: String): Measure? {
        val text =
            spelled(written.trim())
                .replace("²", "^2")
                .replace("³", "^3")
                .replace("⁻¹", "^-1")
                .replace("⁻²", "^-2")
                .replace('·', ' ')
                .replace('*', ' ')
                // "ms^-1" is how metres per second is written at school, not "per millisecond".
                .replace(METRES_PER_SECOND, "m s^-$1")
        val product = text.takeIf { it.isNotEmpty() && it.length <= MAX_UNIT }?.let(::multiplied)
        // An offset only means something for the unit on its own.
        val alone = PLAIN[text]
        return if (alone != null) product?.copy(offset = alone.offset) else product
    }

    /** Everything after the first "/" divides. */
    private fun multiplied(text: String): Measure? {
        var result = Measure(1.0, NONE)
        for ((index, half) in text.split('/').withIndex()) {
            val parts =
                half
                    .trim()
                    .removeSurrounding("(", ")")
                    .split(Regex("""\s+"""))
                    .filter(String::isNotEmpty)
            val read = parts.map { part(it) }
            if (read.isEmpty() || read.any { it == null }) return null
            for ((unit, power) in read.filterNotNull()) {
                val times = power * if (index == 0) 1 else -1
                result = Measure(result.factor * Math.pow(unit.factor, times.toDouble()), result.dimension * unit.dimension.pow(times))
            }
        }
        return result
    }

    private fun part(written: String): Pair<Measure, Int>? {
        val (symbol, power) = PART.matchEntire(written)?.destructured ?: return null
        return named(symbol)?.let { it to power.ifEmpty { "1" }.toInt() }
    }
}
