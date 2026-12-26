package com.gru.app.ai.speech

import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.aiapi.SpeechEvent
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** The device reads two sentences with an offline voice, naming words as it goes. Skipped if it has no such voice. */
class SystemSpeechTest {
    @Test
    fun aSentenceIsReadToTheEnd() =
        runBlocking {
            val provider = SystemSpeechProvider(InstrumentationRegistry.getInstrumentation().targetContext)
            val voices = withTimeout(TIMEOUT) { provider.voices() }
            assumeTrue("no offline English voice", voices.isNotEmpty())
            val start = System.nanoTime()
            var first = 0L
            val events = mutableListOf<SpeechEvent>()
            withTimeout(TIMEOUT) {
                provider.speak("Momentum is conserved. Energy is too.", null, 1f).collect {
                    if (first == 0L && it is SpeechEvent.Word) first = (System.nanoTime() - start) / 1_000_000
                    events += it
                }
            }
            val words = events.filterIsInstance<SpeechEvent.Word>()
            println("SPEECH voices=${voices.size} words=${words.size} firstWordMs=$first")
            assertEquals(SpeechEvent.Started, events.first())
            assertEquals(SpeechEvent.Finished, events.last())
            assertTrue("words are named in order", words.zipWithNext().all { (a, b) -> a.range.first < b.range.first })
        }

    /** Something else taking the sound, as a call does, pauses the reading; it can then be carried on to the end. */
    @Test
    fun anotherSoundPausesAndItCarriesOn() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val provider = SystemSpeechProvider(context)
            assumeTrue("no offline English voice", withTimeout(TIMEOUT) { provider.voices() }.isNotEmpty())
            val audio = context.getSystemService(AudioManager::class.java)
            val other =
                AudioFocusRequest
                    .Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setOnAudioFocusChangeListener { }
                    .build()
            val events = mutableListOf<SpeechEvent>()
            var asked = false
            withTimeout(TIMEOUT) {
                provider.speak("One two three four five six. Seven eight nine ten.", null, 1f).collect {
                    events += it
                    if (!asked && it is SpeechEvent.Word) {
                        asked = true
                        audio.requestAudioFocus(other)
                    }
                    if (it == SpeechEvent.Interrupted) {
                        audio.abandonAudioFocusRequest(other)
                        provider.resume()
                    }
                }
            }
            assertEquals(1, events.count { it == SpeechEvent.Interrupted })
            assertEquals(SpeechEvent.Finished, events.last())
        }

    private companion object {
        const val TIMEOUT = 60_000L
    }
}
