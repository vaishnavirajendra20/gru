package com.gru.app.core.voice

import android.Manifest
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The microphone opens, gives 16 kHz chunks, and closes when told to. What it hears is not looked at. */
class MicRecorderTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun itListensUntilStopped() =
        runBlocking {
            // Granted to this test's own package only.
            instrumentation.uiAutomation.grantRuntimePermission(
                instrumentation.targetContext.packageName,
                Manifest.permission.RECORD_AUDIO,
            )
            var asked = 0
            val chunks = MicRecorder().record { asked++ >= 5 }.toList()
            assertEquals(5, chunks.size)
            assertTrue(chunks.all { it.sampleRate == 16_000 && it.samples.isNotEmpty() })
            // It can be opened again once closed.
            assertEquals(2, MicRecorder().record { asked++ >= 8 }.toList().size)
        }
}
