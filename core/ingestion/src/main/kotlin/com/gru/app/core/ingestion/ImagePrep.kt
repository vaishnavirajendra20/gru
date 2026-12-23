package com.gru.app.core.ingestion

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.tan

private const val MAX_SKEW = 5f
private const val SKEW_STEP = 0.25f
private const val DARKER_THAN_MEAN = 0.75
private const val MIN_INK = 50
private const val CLIP = 0.01
private const val MIN_SPREAD = 32
private const val LEVELS = 256
private const val HALF_TURN = 180.0

/** Straightening and contrast before recognition (plan T3.2.3), on grey levels 0 to 255. */
object ImagePrep {
    /**
     * The angle in degrees, positive clockwise, by which the lines of text lean. It is the angle at which the dark
     * pixels fall into the fewest, fullest rows.
     */
    fun skew(
        grey: IntArray,
        width: Int,
    ): Float {
        val height = grey.size / width
        val dark = grey.average() * DARKER_THAN_MEAN
        val ink = grey.indices.filter { grey[it] < dark }
        if (ink.size < MIN_INK) return 0f
        val rows = LongArray(height * 2 + width)
        var best = 0f
        var bestScore = -1L
        val steps = (MAX_SKEW / SKEW_STEP).roundToInt()
        for (step in -steps..steps) {
            val angle = step * SKEW_STEP
            val slope = tan(angle * Math.PI / HALF_TURN).toFloat()
            rows.fill(0)
            for (at in ink) {
                val row = (at / width - (at % width) * slope).roundToInt() + height / 2 + width / 2
                if (row in rows.indices) rows[row]++
            }
            val score = rows.sumOf { it * it }
            if (score > bestScore || (score == bestScore && abs(angle) < abs(best))) {
                bestScore = score
                best = angle
            }
        }
        return best
    }

    /** The grey levels that should become black and white, or null when stretching would gain nothing. */
    fun levels(grey: IntArray): Pair<Int, Int>? {
        val histogram = IntArray(LEVELS)
        grey.forEach { histogram[it]++ }

        fun level(share: Double): Int {
            var seen = 0
            for (value in 0 until LEVELS) {
                seen += histogram[value]
                if (seen >= grey.size * share) return value
            }
            return LEVELS - 1
        }
        val black = level(CLIP)
        val white = level(1 - CLIP)
        val full = black <= MIN_SPREAD / 2 && white >= LEVELS - 1 - MIN_SPREAD / 2
        return if (white - black < MIN_SPREAD || full) null else black to white
    }
}
