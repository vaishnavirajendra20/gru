package com.gru.app.core.verification

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext

private const val MAX_BITS = 4000

/** What this engine will not work out; the caller says it could not be checked. */
class MathError(
    message: String,
) : Exception(message)

/** An exact fraction, always in lowest terms with a positive denominator. */
class Rational private constructor(
    val top: BigInteger,
    val bottom: BigInteger,
) : Comparable<Rational> {
    operator fun plus(other: Rational) = of(top * other.bottom + other.top * bottom, bottom * other.bottom)

    operator fun minus(other: Rational) = this + -other

    operator fun times(other: Rational) = of(top * other.top, bottom * other.bottom)

    operator fun div(other: Rational) = of(top * other.bottom, bottom * other.top)

    operator fun unaryMinus() = Rational(top.negate(), bottom)

    val isZero get() = top.signum() == 0
    val isWhole get() = bottom == BigInteger.ONE

    val sign get() = top.signum()

    fun toDouble(): Double = BigDecimal(top).divide(BigDecimal(bottom), MathContext.DECIMAL64).toDouble()

    fun pow(times: Int): Rational {
        if (times < 0) return ONE / pow(-times)
        if (maxOf(top.bitLength(), bottom.bitLength()).toLong() * times > MAX_BITS) throw MathError("number too large")
        return Rational(top.pow(times), bottom.pow(times))
    }

    override fun compareTo(other: Rational) = (top * other.bottom).compareTo(other.top * bottom)

    override fun equals(other: Any?) = other is Rational && top == other.top && bottom == other.bottom

    override fun hashCode() = top.hashCode() * HASH + bottom.hashCode()

    override fun toString() = if (isWhole) top.toString() else "$top/$bottom"

    companion object {
        private const val HASH = 31
        val ZERO = Rational(BigInteger.ZERO, BigInteger.ONE)
        val ONE = Rational(BigInteger.ONE, BigInteger.ONE)

        fun of(
            top: BigInteger,
            bottom: BigInteger = BigInteger.ONE,
        ): Rational {
            if (bottom.signum() == 0) throw MathError("division by zero")
            if (maxOf(top.bitLength(), bottom.bitLength()) > MAX_BITS) throw MathError("number too large")
            var common = top.gcd(bottom)
            if (bottom.signum() < 0) common = common.negate()
            return Rational(top / common, bottom / common)
        }

        fun of(value: Long) = of(BigInteger.valueOf(value))

        /** "12", "0.25" or "3/4", exactly. */
        fun parse(text: String): Rational? {
            val parts = text.trim().split('/')
            val values = parts.map { it.trim().toBigDecimalOrNull() ?: return null }.map(::exact)
            return when (values.size) {
                1 -> values[0]
                2 -> if (values[1].isZero) null else values[0] / values[1]
                else -> null
            }
        }
    }
}

/** A written decimal as the fraction it stands for. */
private fun exact(value: BigDecimal): Rational =
    if (value.scale() <= 0) {
        Rational.of(value.toBigIntegerExact())
    } else {
        Rational.of(value.unscaledValue(), BigInteger.TEN.pow(value.scale()))
    }

/** The exact square root, if there is one. */
fun Rational.root(): Rational? {
    if (sign < 0) return null
    val up = wholeRoot(top)
    val down = wholeRoot(bottom)
    return if (up * up == top && down * down == bottom) Rational.of(up, down) else null
}

/** The square root rounded down, by Newton's method; BigInteger has its own only from Android 13. */
private fun wholeRoot(value: BigInteger): BigInteger {
    if (value.signum() == 0) return value
    var guess = BigInteger.ONE.shiftLeft((value.bitLength() + 1) / 2)
    var next = (guess + value / guess).shiftRight(1)
    while (next < guess) {
        guess = next
        next = (guess + value / guess).shiftRight(1)
    }
    return guess
}
