package com.gru.app.core.verification

import com.gru.app.core.model.ErrorType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class UnitsTest {
    private fun quantity(text: String) = Quantity.parse(text)!!

    private fun fit(
        given: String,
        expected: String,
    ) = judge(quantity(given), quantity(expected)).fit

    @Test
    fun convertingThereAndBackChangesNothing() {
        val random = Random(SEED)
        val pairs = listOf("km" to "m", "km/h" to "m/s", "g/cm^3" to "kg/m^3", "°C" to "K", "eV" to "J", "min" to "s", "mL" to "L")
        repeat(ROUNDS) {
            val (from, to) = pairs[it % pairs.size]
            val value = random.nextDouble(-SPAN, SPAN)
            val there = Quantity(value, "$value", from, Units.parse(from)!!).to(to)!!
            val back = Quantity(there, "$there", to, Units.parse(to)!!).to(from)!!
            assertEquals("$value $from", value, back, TOLERANCE)
        }
        assertEquals(10.0, quantity("36 km/h").to("m/s")!!, TOLERANCE)
        assertEquals(298.15, quantity("25 °C").to("K")!!, TOLERANCE)
        assertNull(quantity("3 m").to("s"))
        assertNull(Units.parse("bananas"))
        assertEquals(3e8, quantity("3 × 10^8 m/s").si, 1.0)
    }

    @Test
    fun answersAreJudgedWithTheirUnits() {
        assertEquals(Fit.CORRECT, fit("36 km/h", "10 m/s"))
        assertEquals(Fit.CORRECT, fit("9.81 m s^-2", "9.8 m/s^2"))
        assertEquals(Fit.UNIT_MISSING, fit("15", "15 N"))
        assertEquals(Fit.WRONG_KIND_OF_UNIT, fit("15 kg", "15 N"))
        assertEquals(Fit.OFF_BY_A_POWER_OF_TEN, fit("15 m", "15 km"))
        assertEquals(Fit.ROUNDED_TOO_FAR, fit("20 J", "18 J".replace("18", "24")))
        assertEquals(Fit.WRONG_VALUE, fit("37 J", "24 J"))
        assertEquals(3, quantity("0.0250 m").figures)
        assertEquals("0.0123", significant(0.012345, 3))
    }

    @Test
    fun dimensionsOfAFormulaMustMatch() {
        val units = mapOf("v" to "m/s", "u" to "m/s", "a" to "m/s^2", "t" to "s", "s" to "m")
        assertNull(dimensionMismatch("v = u + a t", units))
        assertNull(dimensionMismatch("v^2 = u^2 + 2 a s", units))
        assertNull(dimensionMismatch("v = sqrt(2 a s)", units))
        assertNotNull(dimensionMismatch("v = u + a", units))
        assertNotNull(dimensionMismatch("s = u t^2", units))
        assertEquals("kg", Constants.named("m_e")!!.unit)
        Constants.all.forEach { assertNotNull(it.unit, Units.parse(it.unit)) }
    }

    @Test
    fun workingWithUnitsIsChecked() {
        fun wrong(line: String) = UnitWorking.check(listOf(line)) as? StepReport.Wrong
        assertTrue(UnitWorking.check(listOf("s = 5 m/s * 3 s = 15 m")) is StepReport.Right)
        assertEquals(ErrorType.UNITS, wrong("F = 2 kg * 3 m/s^2 = 6 J")?.type)
        assertEquals(ErrorType.ARITHMETIC, wrong("F = 2 kg * 3 m/s^2 = 5 N")?.type)
        assertEquals(ErrorType.UNITS, wrong("3 m + 2 s = 5 m")?.type)
        assertNull(UnitWorking.check(listOf("a force is a push")))
    }

    private companion object {
        const val SEED = 7
        const val ROUNDS = 200
        const val SPAN = 1000.0
        const val TOLERANCE = 1e-6
    }
}
