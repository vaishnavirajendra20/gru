package com.gru.app.ai.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.gru.app.core.aiapi.SpeechEvent
import com.gru.app.core.aiapi.SpeechSynthesisProvider
import com.gru.app.core.aiapi.VoiceId
import com.gru.app.core.model.AppError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.Locale

private const val ENGLISH = "en"

/**
 * The device's own speech engine, restricted to English voices that say they need no network. The words go to that
 * engine, which is a separate app on the device; this app has no network itself.
 */
class SystemSpeechProvider(
    context: Context,
) : SpeechSynthesisProvider {
    private val app = context.applicationContext
    private val audio = app.getSystemService(AudioManager::class.java)
    private var engine: TextToSpeech? = null
    private var ready = CompletableDeferred<Boolean>()

    private var reading: Reading? = null

    /** One text being read: [from] is where to carry on after a pause. */
    private inner class Reading(
        val text: String,
        val out: ProducerScope<SpeechEvent>,
    ) {
        var from = 0
        var queued = emptyList<IntRange>()
        var run = 0
    }

    private val attributes =
        AudioAttributes
            .Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

    // A phone call or another player takes over: stop where we are, so that it can be carried on.
    private val focus =
        AudioFocusRequest
            .Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener {
                if (it < 0) {
                    pause()
                    reading?.out?.trySend(SpeechEvent.Interrupted)
                }
            }.build()

    private suspend fun engine(): TextToSpeech? {
        if (engine == null) {
            ready = CompletableDeferred()
            val result = ready
            engine = TextToSpeech(app) { result.complete(it == TextToSpeech.SUCCESS) }
        }
        return if (ready.await()) engine else null.also { close() }
    }

    private fun offline(tts: TextToSpeech): List<Voice> =
        runCatching { tts.voices.orEmpty() }
            .getOrDefault(emptySet())
            .filter { it.locale.language == ENGLISH && !it.isNetworkConnectionRequired }
            .filterNot { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in it.features.orEmpty() }
            .sortedWith(compareBy({ it.locale != Locale.getDefault() }, { it.name }))

    override suspend fun voices(): List<VoiceId> = engine()?.let { tts -> offline(tts).map { VoiceId(it.name) } }.orEmpty()

    override fun speak(
        text: String,
        voice: VoiceId?,
        rate: Float,
    ): Flow<SpeechEvent> =
        callbackFlow {
            val tts = engine()
            val chosen = tts?.let { open -> offline(open).let { all -> all.find { it.name == voice?.value } ?: all.firstOrNull() } }
            if (tts == null || chosen == null) {
                trySend(SpeechEvent.Failed(AppError.ModelMissing))
                close()
            } else {
                tts.voice = chosen
                tts.setSpeechRate(rate)
                tts.setAudioAttributes(attributes)
                val started = Reading(text, this)
                reading = started
                tts.setOnUtteranceProgressListener(progress)
                audio.requestAudioFocus(focus)
                trySend(SpeechEvent.Started)
                queue(started)
            }
            awaitClose { stop() }
        }

    /** Queues what is left to read, a sentence at a time, each known by where it starts. */
    private fun queue(now: Reading) {
        val tts = engine ?: return
        now.run++
        now.queued = sentences(now.text, now.from, TextToSpeech.getMaxSpeechInputLength())
        now.queued.forEachIndexed { index, range ->
            val mode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            tts.speak(now.text.substring(range), mode, null, "${now.run}:$index")
        }
        if (now.queued.isEmpty()) finish(now)
    }

    private fun finish(now: Reading) {
        now.out.trySend(SpeechEvent.Finished)
        now.out.close()
    }

    /** The sentence an utterance id stands for, if it belongs to what is queued now. */
    private fun sentence(id: String?): Pair<Reading, Int>? {
        val now = reading ?: return null
        val (run, index) = id?.split(':')?.takeIf { it.size == 2 } ?: return null
        return (now to index.toInt()).takeIf { run.toInt() == now.run }
    }

    private val progress =
        object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val (now, index) = sentence(utteranceId) ?: return
                now.from = now.queued[index].first
            }

            override fun onRangeStart(
                utteranceId: String?,
                start: Int,
                end: Int,
                frame: Int,
            ) {
                val (now, index) = sentence(utteranceId) ?: return
                val base = now.queued[index].first
                now.from = base + start
                now.out.trySend(SpeechEvent.Word(base + start until base + end))
            }

            override fun onDone(utteranceId: String?) {
                val (now, index) = sentence(utteranceId) ?: return
                if (index == now.queued.lastIndex) finish(now)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                val (now, _) = sentence(utteranceId) ?: return
                now.out.trySend(SpeechEvent.Failed(AppError.ModelCorrupt))
                now.out.close()
            }
        }

    override fun pause() {
        val now = reading ?: return
        now.run++
        engine?.stop()
    }

    override fun resume() {
        val now = reading ?: return
        audio.requestAudioFocus(focus)
        queue(now)
    }

    override fun stop() {
        val now = reading ?: return
        reading = null
        now.run++
        engine?.stop()
        audio.abandonAudioFocusRequest(focus)
        now.out.close()
    }

    private fun close() {
        engine?.shutdown()
        engine = null
    }
}
