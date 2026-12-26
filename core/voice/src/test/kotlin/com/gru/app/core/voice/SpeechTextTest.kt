package com.gru.app.core.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechTextTest {
    @Test
    fun `citations and markup are not read out`() {
        assertEquals("Momentum is conserved. See page 14.", SpeechText.prepare("**Momentum** is conserved [S1]. See p. 14 [2, 3]."))
    }

    @Test
    fun `equations and symbols are said in words`() {
        assertEquals("Here E equals m c squared now.", SpeechText.prepare("Here \$E = m c^2\$ now.").replace("  ", " "))
        assertEquals("g is about 9.8 metres per second squared", SpeechText.prepare("g ≈ 9.8 m/s²"))
        assertEquals("It boils at 100 degrees Celsius.", SpeechText.prepare("It boils at 100°C."))
    }
}
