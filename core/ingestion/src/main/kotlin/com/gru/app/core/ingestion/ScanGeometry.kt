package com.gru.app.core.ingestion

import kotlin.math.hypot

/** A point in a picture, as fractions of its width and height. */
data class Corner(
    val x: Float,
    val y: Float,
)

/** The corners of a page, clockwise from the top left. */
data class Quad(
    val topLeft: Corner,
    val topRight: Corner,
    val bottomRight: Corner,
    val bottomLeft: Corner,
) {
    val corners get() = listOf(topLeft, topRight, bottomRight, bottomLeft)

    /** This page with corner [index] of [corners] moved. */
    fun moved(
        index: Int,
        to: Corner,
    ): Quad =
        when (index) {
            0 -> copy(topLeft = to)
            1 -> copy(topRight = to)
            2 -> copy(bottomRight = to)
            else -> copy(bottomLeft = to)
        }

    /** The size of the straightened page, taking the longer of each pair of opposite sides. */
    fun size(
        width: Int,
        height: Int,
    ): Pair<Int, Int> {
        fun length(
            a: Corner,
            b: Corner,
        ) = hypot((a.x - b.x) * width, (a.y - b.y) * height)

        val across = maxOf(length(topLeft, topRight), length(bottomLeft, bottomRight))
        val down = maxOf(length(topLeft, bottomLeft), length(topRight, bottomRight))
        return maxOf(1, across.toInt()) to maxOf(1, down.toInt())
    }

    companion object {
        val FULL = Quad(Corner(0f, 0f), Corner(1f, 0f), Corner(1f, 1f), Corner(0f, 1f))
    }
}

/** A guess of where the paper is: the largest bright area. The student can move every corner. */
object PageDetector {
    private const val MIN_SHARE = 0.2
    private const val LEVELS = 256

    /** [light] is the brightness, 0 to 255, of a small copy of the picture, row by row. */
    fun detect(
        light: IntArray,
        width: Int,
        height: Int,
    ): Quad {
        val threshold = otsu(light)
        val area = largestArea(BooleanArray(light.size) { light[it] > threshold }, width)
        if (area.size < light.size * MIN_SHARE) return Quad.FULL

        fun corner(score: (Int, Int) -> Int): Corner {
            val at = area.maxBy { score(it % width, it / width) }
            return Corner((at % width) / (width - 1f), (at / width) / (height - 1f))
        }
        return Quad(corner { x, y -> -x - y }, corner { x, y -> x - y }, corner { x, y -> x + y }, corner { x, y -> y - x })
    }

    /** The brightness that best splits the picture into paper and background. */
    private fun otsu(light: IntArray): Int {
        val count = IntArray(LEVELS)
        light.forEach { count[it.coerceIn(0, LEVELS - 1)]++ }
        val sum = count.indices.sumOf { it.toLong() * count[it] }
        var below = 0L
        var belowSum = 0L
        var best = 0.0
        var threshold = 0
        for (level in 0 until LEVELS) {
            below += count[level]
            belowSum += level.toLong() * count[level]
            val above = light.size - below
            if (below == 0L || above == 0L) continue
            val gap = belowSum.toDouble() / below - (sum - belowSum).toDouble() / above
            val spread = below.toDouble() * above * gap * gap
            if (spread > best) {
                best = spread
                threshold = level
            }
        }
        return threshold
    }

    private fun largestArea(
        bright: BooleanArray,
        width: Int,
    ): List<Int> {
        val seen = BooleanArray(bright.size)
        var largest = emptyList<Int>()
        for (start in bright.indices) {
            if (!bright[start] || seen[start]) continue
            val area = mutableListOf(start)
            seen[start] = true
            var next = 0
            while (next < area.size) {
                val at = area[next++]
                for (near in neighbours(at, width, bright.size)) {
                    if (bright[near] && !seen[near]) {
                        seen[near] = true
                        area += near
                    }
                }
            }
            if (area.size > largest.size) largest = area
        }
        return largest
    }

    private fun neighbours(
        at: Int,
        width: Int,
        size: Int,
    ): IntArray {
        val x = at % width
        return intArrayOf(
            if (x > 0) at - 1 else at,
            if (x < width - 1) at + 1 else at,
            if (at >= width) at - width else at,
            if (at + width < size) at + width else at,
        )
    }
}
