package com.gru.app.core.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.gru.app.core.aiapi.AudioChunk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

private const val RATE = 16_000
private const val CHUNK = RATE / 10
private const val BUFFERED_CHUNKS = 4
private const val LONGEST_CHUNKS = 300

/** The microphone could not be opened, or another app has it. */
class MicUnavailable : Exception()

/**
 * The microphone, only while a flow is being collected: it is open from the first chunk until [stop] says so, 30
 * seconds have passed, or the collector leaves. Nothing is written anywhere. The caller must hold the permission.
 */
class MicRecorder {
    @SuppressLint("MissingPermission")
    fun record(stop: () -> Boolean): Flow<AudioChunk> =
        flow {
            val format = AudioFormat.ENCODING_PCM_16BIT
            val channel = AudioFormat.CHANNEL_IN_MONO
            val smallest = AudioRecord.getMinBufferSize(RATE, channel, format)
            val size = maxOf(smallest, CHUNK * BUFFERED_CHUNKS * Short.SIZE_BYTES)
            val record =
                try {
                    AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, channel, format, size)
                } catch (ignored: IllegalArgumentException) {
                    throw MicUnavailable()
                }
            try {
                if (record.state != AudioRecord.STATE_INITIALIZED) throw MicUnavailable()
                record.startRecording()
                if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) throw MicUnavailable()
                var chunks = 0
                while (!stop() && chunks < LONGEST_CHUNKS) {
                    currentCoroutineContext().ensureActive()
                    val buffer = ShortArray(CHUNK)
                    val read = record.read(buffer, 0, buffer.size)
                    if (read < 0) throw MicUnavailable()
                    emit(AudioChunk(buffer.copyOf(read), RATE))
                    chunks++
                }
            } finally {
                record.release()
            }
        }.flowOn(Dispatchers.IO)
}
