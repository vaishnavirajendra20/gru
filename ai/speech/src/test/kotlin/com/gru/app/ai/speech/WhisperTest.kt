package com.gru.app.ai.speech

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class WhisperTest {
    /** Values that `log_mel` in `tools/eval_speech.py` gives for one second of a 440 Hz tone. */
    @Test
    fun `the sound picture matches the reference`() {
        val tone = FloatArray(SAMPLE_RATE) { (0.5 * sin(2 * PI * 440 * it / SAMPLE_RATE)).toFloat() }
        val mel = WhisperFeatures.of(tone)
        listOf(
            Triple(0, 0, 0.9833f),
            Triple(11, 10, 1.4382f),
            Triple(10, 50, 1.3487f),
            Triple(40, 50, -0.5618f),
            Triple(5, 100, 0.8977f),
            Triple(0, 2999, -0.5618f),
        ).forEach { (band, time, value) -> assertEquals("$band,$time", value, mel[band * MEL_FRAMES + time], 0.002f) }
    }

    @Test
    fun `tokens become words and unsure ones are named`() {
        // "Ġ" stands for a space in the byte alphabet.
        val tokens = WhisperTokens(listOf("ĠThe", "Ġmole", "cule", "Ġmoves", "."))
        val words = tokens.words(listOf(0, 1, 2, 3, 4), listOf(0.9f, 0.9f, 0.2f, 0.9f, 0.9f), 0.5f)
        assertEquals("The molecule moves.", words.text)
        assertEquals(listOf("molecule"), words.unsure)
    }
}
