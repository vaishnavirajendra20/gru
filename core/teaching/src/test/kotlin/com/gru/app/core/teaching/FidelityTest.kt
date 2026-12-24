package com.gru.app.core.teaching

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val OHM =
    "Ohm's law says V = IR. It holds only if the temperature stays constant. It was published in 1827."

class FidelityTest {
    @Test
    fun lostNumbersFormulasAndConditionsAreSeen() {
        assertEquals(emptyList<String>(), lost(OHM, "V = IR, only if temperature is constant (1827)."))
        val lost = lost(OHM, "Voltage is current times resistance.")
        assertTrue(lost.toString(), lost.containsAll(listOf("1827", "V = IR", "only", "if", "constant")))
    }

    @Test
    fun aDroppedNotIsSeen() {
        assertTrue("not" in lost("Isotopes do not differ in protons.", "Isotopes differ in protons."))
    }

    @Test
    fun aReversedClaimIsSeen() {
        val source = "Energy cannot be created or destroyed, only transferred from one form to another."
        assertTrue(reverses(source, "It can be created or destroyed, only transferred from one form to another."))
        assertFalse(reverses(source, "Energy cannot be created or destroyed."))
        assertFalse(reverses(source, "Heat flows from hot to cold."))
    }
}
