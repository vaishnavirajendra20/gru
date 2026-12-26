package com.gru.app.core.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandsTest {
    @Test
    fun `whole phrases are orders however they are punctuated`() {
        assertEquals(VoiceCommand.EXPLAIN, VoiceCommands.parse("Explain this, please."))
        assertEquals(VoiceCommand.STOP, VoiceCommands.parse("Stop."))
        assertEquals(VoiceCommand.NEXT_STEP, VoiceCommands.parse("What's the next step?"))
    }

    @Test
    fun `a question that only contains such words is not an order`() {
        listOf("Why does the ball stop?", "Explain this reaction to me using moles", "What is the next step in mitosis?", "")
            .forEach { assertNull(it, VoiceCommands.parse(it)) }
    }

    @Test
    fun `pointing words are noticed`() {
        assertTrue(VoiceCommands.pointsHere("What does this paragraph mean?"))
        assertTrue(VoiceCommands.pointsHere("Why is that formula squared?"))
        assertTrue(!VoiceCommands.pointsHere("Is it true that acids are sour?"))
    }
}
