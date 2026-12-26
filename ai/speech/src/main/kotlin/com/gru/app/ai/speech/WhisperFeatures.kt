package com.gru.app.ai.speech

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal const val SAMPLE_RATE = 16_000
internal const val MEL_BANDS = 80
internal const val MEL_FRAMES = 3000
private const val FFT = 400
private const val HOP = 160
private const val BINS = FFT / 2 + 1

private const val LINEAR_BELOW = 1000.0
private const val LINEAR_STEP = 200.0 / 3
private const val BREAK_MEL = 15.0
private const val LOG_STEPS = 27.0
private const val LOG_SPAN = 6.4
private const val QUIETEST = 1e-10
private const val RANGE = 8.0
private const val SHIFT = 4.0

/**
 * The picture of sound Whisper reads: 30 seconds as 80 mel bands every 10 ms, the same numbers its own code makes
 * (checked against `tools/eval_speech.py`).
 */
internal object WhisperFeatures {
    private val window = DoubleArray(FFT) { 0.5 - 0.5 * cos(2 * PI * it / FFT) }
    private val cosines = DoubleArray(FFT) { cos(2 * PI * it / FFT) }
    private val sines = DoubleArray(FFT) { sin(2 * PI * it / FFT) }
    private val filters = melFilters()

    /** [samples] are 16 kHz mono in -1..1; only the first 30 seconds count. Row by row: band, then time. */
    fun of(samples: FloatArray): FloatArray {
        val length = min(samples.size, MEL_FRAMES * HOP)
        val mel = DoubleArray(MEL_BANDS * MEL_FRAMES) { log10(QUIETEST) }
        val frame = DoubleArray(FFT)
        val power = DoubleArray(BINS)
        for (t in 0 until MEL_FRAMES) {
            val start = t * HOP - FFT / 2
            // Past the end of the recording there is only silence, which is already filled in.
            if (start >= length) break
            for (i in 0 until FFT) frame[i] = at(samples, length, start + i) * window[i]
            spectrum(frame, power)
            for (band in 0 until MEL_BANDS) {
                var sum = 0.0
                for (bin in 0 until BINS) sum += filters[band][bin] * power[bin]
                mel[band * MEL_FRAMES + t] = log10(max(sum, QUIETEST))
            }
        }
        val floor = mel.max() - RANGE
        return FloatArray(mel.size) { ((max(mel[it], floor) + SHIFT) / SHIFT).toFloat() }
    }

    /** The recording padded to 30 seconds with silence, and mirrored before its start. */
    private fun at(
        samples: FloatArray,
        length: Int,
        index: Int,
    ): Double {
        val i = if (index < 0) -index else index
        return if (i < length) samples[i].toDouble() else 0.0
    }

    private fun spectrum(
        frame: DoubleArray,
        power: DoubleArray,
    ) {
        for (bin in 0 until BINS) {
            var real = 0.0
            var imaginary = 0.0
            var angle = 0
            for (i in 0 until FFT) {
                real += frame[i] * cosines[angle]
                imaginary += frame[i] * sines[angle]
                angle += bin
                if (angle >= FFT) angle -= FFT
            }
            power[bin] = real * real + imaginary * imaginary
        }
    }

    private fun toMel(hz: Double) =
        if (hz < LINEAR_BELOW) hz / LINEAR_STEP else BREAK_MEL + ln(hz / LINEAR_BELOW) * LOG_STEPS / ln(LOG_SPAN)

    private fun toHz(mel: Double) =
        if (mel < BREAK_MEL) mel * LINEAR_STEP else LINEAR_BELOW * exp((mel - BREAK_MEL) * ln(LOG_SPAN) / LOG_STEPS)

    /** Triangles spaced on the mel scale (Slaney), each with the same area. */
    private fun melFilters(): Array<DoubleArray> {
        val top = toMel(SAMPLE_RATE / 2.0)
        val points = DoubleArray(MEL_BANDS + 2) { toHz(top * it / (MEL_BANDS + 1)) }
        return Array(MEL_BANDS) { band ->
            val (low, mid, high) = Triple(points[band], points[band + 1], points[band + 2])
            DoubleArray(BINS) { bin ->
                val hz = bin * SAMPLE_RATE.toDouble() / FFT
                max(0.0, min((hz - low) / (mid - low), (high - hz) / (high - mid))) * 2 / (high - low)
            }
        }
    }
}
