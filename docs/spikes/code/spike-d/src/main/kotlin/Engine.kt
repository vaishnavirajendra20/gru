package spiked

import java.math.BigInteger

/** Exact rational number. */
class Q private constructor(val n: BigInteger, val d: BigInteger) : Comparable<Q> {
    operator fun plus(o: Q) = of(n * o.d + o.n * d, d * o.d)
    operator fun minus(o: Q) = of(n * o.d - o.n * d, d * o.d)
    operator fun times(o: Q) = of(n * o.n, d * o.d)
    operator fun div(o: Q): Q {
        require(o.n.signum() != 0) { "division by zero" }
        return of(n * o.d, d * o.n)
    }
    operator fun unaryMinus() = Q(n.negate(), d)
    val isZero get() = n.signum() == 0
    val isInteger get() = d == BigInteger.ONE
    override fun compareTo(other: Q) = (n * other.d).compareTo(other.n * d)
    override fun equals(other: Any?) = other is Q && n == other.n && d == other.d
    override fun hashCode() = n.hashCode() * 31 + d.hashCode()
    override fun toString() = if (isInteger) n.toString() else "$n/$d"

    companion object {
        val ZERO = Q(BigInteger.ZERO, BigInteger.ONE)
        val ONE = Q(BigInteger.ONE, BigInteger.ONE)
        fun of(n: BigInteger, d: BigInteger): Q {
            require(d.signum() != 0) { "zero denominator" }
            val g = n.gcd(d).let { if (it.signum() == 0) BigInteger.ONE else it }
            val s = if (d.signum() < 0) BigInteger.ONE.negate() else BigInteger.ONE
            return Q(n / g * s, d / g * s)
        }
        fun of(n: Long, d: Long = 1) = of(BigInteger.valueOf(n), BigInteger.valueOf(d))
    }
}

/** Polynomial in x with rational coefficients; index = power. */
class Poly(coeffs: List<Q>) {
    val c: List<Q> = coeffs.dropLastWhile { it.isZero }
    val degree get() = if (c.isEmpty()) -1 else c.size - 1
    fun coef(i: Int) = c.getOrElse(i) { Q.ZERO }
    operator fun plus(o: Poly) = Poly(List(maxOf(c.size, o.c.size)) { coef(it) + o.coef(it) })
    operator fun minus(o: Poly) = Poly(List(maxOf(c.size, o.c.size)) { coef(it) - o.coef(it) })
    operator fun unaryMinus() = Poly(c.map { -it })
    operator fun times(o: Poly): Poly {
        if (c.isEmpty() || o.c.isEmpty()) return ZERO
        val out = MutableList(c.size + o.c.size - 1) { Q.ZERO }
        for (i in c.indices) for (j in o.c.indices) out[i + j] = out[i + j] + c[i] * o.c[j]
        return Poly(out)
    }
    fun pow(k: Int): Poly {
        require(k >= 0) { "negative power" }
        var r = ONE
        repeat(k) { r = r * this }
        return r
    }
    fun derivative() = Poly(c.drop(1).mapIndexed { i, q -> q * Q.of((i + 1).toLong()) })
    fun antiderivative() = Poly(listOf(Q.ZERO) + c.mapIndexed { i, q -> q / Q.of((i + 1).toLong()) })
    fun eval(x: Q): Q = c.foldRight(Q.ZERO) { q, acc -> acc * x + q }
    val constant: Q? get() = if (degree <= 0) coef(0) else null
    override fun equals(other: Any?) = other is Poly && c == other.c
    override fun hashCode() = c.hashCode()

    companion object {
        val ZERO = Poly(emptyList())
        val ONE = Poly(listOf(Q.ONE))
        val X = Poly(listOf(Q.ZERO, Q.ONE))
        fun const(q: Q) = Poly(listOf(q))
    }
}

class ParseError(msg: String) : Exception(msg)

/** Recursive-descent parser for expressions in x: + - * / ^ ( ), integers, implicit multiplication, division by constants only. */
class Parser(src: String) {
    private val s = src.replace("−", "-").filter { !it.isWhitespace() }
    private var i = 0

    fun parse(): Poly {
        val p = expr()
        if (i != s.length) throw ParseError("unexpected '${s[i]}' at $i in '$s'")
        return p
    }

    private fun expr(): Poly {
        var r = term()
        while (i < s.length && (s[i] == '+' || s[i] == '-')) {
            val op = s[i++]
            val t = term()
            r = if (op == '+') r + t else r - t
        }
        return r
    }

    private fun startsFactor() = i < s.length && (s[i] == 'x' || s[i] == '(' || s[i].isDigit())

    private fun term(): Poly {
        var r = unary()
        while (i < s.length) {
            when {
                s[i] == '*' -> { i++; r = r * unary() }
                s[i] == '/' -> {
                    i++
                    val den = unary().constant ?: throw ParseError("division by a non-constant")
                    r = r * Poly.const(Q.ONE / den)
                }
                s[i] == 'x' || s[i] == '(' -> r = r * unary() // implicit: 2x, (x+1)(x+2), x(x+1)
                else -> break
            }
        }
        return r
    }

    private fun unary(): Poly {
        if (i < s.length && s[i] == '-') { i++; return -unary() }
        if (i < s.length && s[i] == '+') { i++; return unary() }
        return power()
    }

    private fun power(): Poly {
        val base = atom()
        if (i < s.length && s[i] == '^') {
            i++
            val neg = i < s.length && s[i] == '-'
            if (neg) i++
            val start = i
            while (i < s.length && s[i].isDigit()) i++
            if (start == i) throw ParseError("exponent expected")
            val k = s.substring(start, i).toInt()
            if (neg) throw ParseError("negative exponents unsupported")
            return base.pow(k)
        }
        return base
    }

    private fun atom(): Poly {
        if (i >= s.length) throw ParseError("unexpected end of '$s'")
        return when {
            s[i] == '(' -> { i++; val p = expr(); if (i >= s.length || s[i] != ')') throw ParseError("missing )"); i++; p }
            s[i] == 'x' -> { i++; Poly.X }
            s[i].isDigit() -> {
                val start = i
                while (i < s.length && s[i].isDigit()) i++
                Poly.const(Q.of(BigInteger(s.substring(start, i)), BigInteger.ONE))
            }
            else -> throw ParseError("unexpected '${s[i]}' in '$s'")
        }
    }
}

sealed class Solutions {
    data class Exact(val roots: Set<Q>) : Solutions()
    data object All : Solutions()
    data object Irrational : Solutions()
}

object Engine {
    fun parse(src: String) = Parser(src).parse()

    fun equation(src: String): Poly {
        val parts = src.split("=")
        if (parts.size != 2) throw ParseError("not an equation: '$src'")
        return parse(parts[0]) - parse(parts[1])
    }

    /** Solve p(x) = 0 for degree at most 2 over the rationals. */
    fun solve(p: Poly): Solutions =
        when (p.degree) {
            -1 -> Solutions.All
            0 -> Solutions.Exact(emptySet())
            1 -> Solutions.Exact(setOf(-p.coef(0) / p.coef(1)))
            2 -> {
                val a = p.coef(2); val b = p.coef(1); val c = p.coef(0)
                val disc = b * b - Q.of(4) * a * c
                val sn = isqrt(disc.n); val sd = isqrt(disc.d)
                if (disc < Q.ZERO) {
                    Solutions.Exact(emptySet())
                } else if (sn == null || sd == null) {
                    Solutions.Irrational
                } else {
                    val root = Q.of(sn, sd)
                    val two = Q.of(2) * a
                    Solutions.Exact(setOf((-b + root) / two, (-b - root) / two))
                }
            }
            else -> throw ParseError("degree ${p.degree} unsupported")
        }

    private fun isqrt(v: BigInteger): BigInteger? {
        val r = v.sqrt()
        return if (r * r == v) r else null
    }

    fun formatRoots(r: Solutions): String =
        when (r) {
            is Solutions.Exact -> r.roots.sorted().joinToString(" or ") { "x = $it" }
            Solutions.All -> "all x"
            Solutions.Irrational -> "irrational roots"
        }

    fun parseRational(src: String): Q {
        val t = src.trim()
        return if ("/" in t) {
            val (a, b) = t.split("/")
            Q.of(BigInteger(a.trim()), BigInteger(b.trim()))
        } else {
            Q.of(BigInteger(t), BigInteger.ONE)
        }
    }

    /** Parses "x = a or x = b" (also a single "x = a"). */
    fun parseRootList(src: String): Set<Q> = src.split(" or ").map { parseRational(it.substringAfter("=")) }.toSet()
}
