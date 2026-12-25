package com.gru.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class LatexTest {
    @Test
    fun equationsAreWrittenInSymbols() {
        val wanted =
            mapOf(
                """v = u + a t""" to "v = u + at",
                """s = u t + \frac { 1 } { 2 } a t ^ { 2 }""" to "s = ut + (1/2)at²",
                """x = { \frac { - b \pm { \sqrt { b ^ { 2 } - 4 a c } } } { 2 a } }""" to "x = (−b ± √(b² − 4ac))/(2a)",
                """\operatorname { s i n } ^ { 2 } \theta + \cos^2 \theta = 1""" to "sin² θ + cos² θ = 1",
                """F = G \frac{m_1 m_2}{r^2}""" to "F = Gm₁m₂/r²",
                """\int_0^1 x^2 dx""" to "∫₀¹x²dx",
                """\sqrt[3]{8} = 2""" to "∛8 = 2",
                """e^{-kt}""" to "e^(−kt)",
                """\unknown{x}""" to "unknown x",
            )
        wanted.forEach { (latex, symbols) -> assertEquals(latex, symbols, Latex.symbols(latex)) }
    }

    @Test
    fun equationsCanBeSaid() {
        assertEquals("E equals m c squared", Latex.spoken("E = mc^2"))
        assertEquals("the fraction m over V, end fraction", Latex.spoken("""\frac{m}{V}"""))
        assertEquals("the square root of x plus 1, end root", Latex.spoken("""\sqrt{x+1}"""))
    }

    @Test
    fun answersAreCutAtDisplayedEquations() {
        val parts = Latex.parts("Use \$\$v = u + at\$\$ where \\(a\\) is in \$m s^{-2}\$. It costs \$5 or \$10.")
        assertEquals(
            listOf(MathPart.Equation("v = u + at"), MathPart.Words("where a is in ms⁻². It costs \$5 or \$10.")),
            parts.drop(1),
        )
        assertEquals(MathPart.Words("Use"), parts.first())
    }

    @Test
    fun brokenLatexIsStillRead() {
        listOf("}", "{", "\\frac", "x^", "\\sqrt[", "{".repeat(500), "\\frac".repeat(500)).forEach {
            Latex.symbols(it)
            Latex.spoken(it)
        }
    }
}
