package com.gru.app.ai.ocr

private const val PIXEL_THRESHOLD = 0.3f
private const val BOX_THRESHOLD = 0.6f
private const val UNCLIP = 1.5f
private const val MIN_SIDE = 3

/** A text line in the pixels of the detector's map; [right] and [bottom] are exclusive. */
internal data class Region(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

/**
 * The DB post-processing of PaddleOCR for upright text: connected pixels above a threshold, kept when they are sure
 * enough on average, then grown, because the network marks only the core of each line. Pages are straightened
 * before detection, so boxes are not rotated.
 */
internal object TextRegions {
    fun find(
        map: FloatArray,
        width: Int,
        height: Int,
    ): List<Region> {
        val seen = BooleanArray(map.size)
        val queue = IntArray(map.size)
        return map.indices.mapNotNull { start ->
            if (seen[start] || map[start] <= PIXEL_THRESHOLD) null else region(map, width, start, seen, queue)
        }
    }

    /** The box of the connected pixels around [start], or null when it is too small or too faint. */
    private fun region(
        map: FloatArray,
        width: Int,
        start: Int,
        seen: BooleanArray,
        queue: IntArray,
    ): Region? {
        val height = map.size / width
        var box = Region(width, height, 0, 0)
        var sum = 0.0
        var head = 0
        var tail = 0

        fun visit(at: Int) {
            if (!seen[at] && map[at] > PIXEL_THRESHOLD) {
                seen[at] = true
                queue[tail++] = at
            }
        }
        visit(start)
        while (head < tail) {
            val at = queue[head++]
            val x = at % width
            val y = at / width
            box = Region(minOf(box.left, x), minOf(box.top, y), maxOf(box.right, x + 1), maxOf(box.bottom, y + 1))
            sum += map[at]
            if (x > 0) visit(at - 1)
            if (x < width - 1) visit(at + 1)
            if (y > 0) visit(at - width)
            if (y < height - 1) visit(at + width)
        }
        val w = box.right - box.left
        val h = box.bottom - box.top
        if (w < MIN_SIDE || h < MIN_SIDE || sum / tail < BOX_THRESHOLD) return null
        val grow = (w * h * UNCLIP / (2 * (w + h))).toInt()
        return Region(maxOf(0, box.left - grow), maxOf(0, box.top - grow), minOf(width, box.right + grow), minOf(height, box.bottom + grow))
    }
}

internal data class Reading(
    val text: String,
    val confidence: Float,
)

/** Greedy CTC: the best class at each step, repeats merged, class 0 (blank) dropped. */
internal class CtcDecoder(
    characters: List<String>,
) {
    /** Blank first and the space last, as PaddleOCR numbers them. */
    private val classes = listOf("") + characters + " "
    val size = classes.size

    fun decode(scores: FloatArray): Reading {
        val text = StringBuilder()
        var sum = 0f
        var count = 0
        var last = 0
        for (step in 0 until scores.size / size) {
            var best = 0
            for (c in 1 until size) if (scores[step * size + c] > scores[step * size + best]) best = c
            if (best != 0 && best != last) {
                text.append(classes[best])
                sum += scores[step * size + best]
                count++
            }
            last = best
        }
        return Reading(text.toString().trim(), if (count == 0) 0f else (sum / count).coerceIn(0f, 1f))
    }
}
