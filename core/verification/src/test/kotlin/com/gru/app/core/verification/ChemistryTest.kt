package com.gru.app.core.verification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChemistryTest {
    private fun balanced(written: String) = reaction(written)?.let { species -> balance(species)?.let { written(species, it) } }

    private fun answer(question: String) = MathExtractor.find(question)?.let(ToolRunner()::run)?.result

    @Test
    fun formulasAreCounted() {
        assertEquals(mapOf("Ca" to 1, "O" to 2, "H" to 2), atoms("Ca(OH)2"))
        assertEquals(mapOf("Cu" to 1, "S" to 1, "O" to 9, "H" to 10), atoms("CuSO4·5H2O"))
        assertEquals(mapOf("S" to 1, "O" to 4, "charge" to -2), atoms("SO₄²⁻"))
        listOf("Xx2", "h2o", "Ca(OH", "", "2+2").forEach { assertNull(it, atoms(it)) }
    }

    @Test
    fun reactionsAreBalanced() {
        assertEquals("2 H2 + O2 → 2 H2O", balanced("H2 + O2 -> H2O"))
        assertEquals("C3H8 + 5 O2 → 3 CO2 + 4 H2O", balanced("C3H8 + O2 = CO2 + H2O"))
        assertEquals("MnO4^- + 5 Fe^2+ + 8 H^+ → Mn^2+ + 5 Fe^3+ + 4 H2O", balanced("MnO4^- + Fe^2+ + H^+ -> Mn^2+ + Fe^3+ + H2O"))
        // Nothing can balance this, and these can be balanced in more than one way.
        assertNull(balanced("H2 -> O2"))
        assertNull(balanced("C + O2 -> CO + CO2"))
    }

    @Test
    fun questionsAreAnswered() {
        assertEquals("18.02 g/mol", answer("What is the molar mass of H2O?"))
        assertEquals("2 Mg + O2 → 2 MgO", answer("Balance the equation: Mg + O2 -> MgO"))
        assertEquals("5000 m", answer("Convert 5 km to m"))
        assertEquals("25 m/s", answer("convert 90 km/h into m/s."))
        assertNull(answer("Convert 5 km to kg"))
        assertNull(answer("Balance your work and sleep"))
    }

    @Test
    fun aStudentsBalancingIsCheckedLineByLine() {
        val problem = "Balance H2 + O2 -> H2O"

        fun check(vararg lines: String) = StepChecker().check(problem, lines.toList())
        assertEquals(StepReport.Right(true, 1), check("2H2 + O2 -> 2H2O"))
        assertEquals(StepReport.Right(false, 1), check("4H2 + 2O2 -> 4H2O"))
        assertEquals("The two sides do not hold the same H.", (check("H2 + O2 -> 2H2O") as StepReport.Wrong).why)
        assertEquals(0, (check("H2 + O2 -> H2O2") as StepReport.Wrong).index)
    }
}
