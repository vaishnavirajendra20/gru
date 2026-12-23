package com.gru.app.ai.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class DecodingTest {
    @Test
    fun ctcMergesRepeatsDropsBlanksAndKnowsTheSpace() {
        val decoder = CtcDecoder(listOf("a", "b"))
        // a a blank a space b
        val best = listOf(1, 1, 0, 1, 3, 2)
        val scores = FloatArray(best.size * decoder.size)
        best.forEachIndexed { step, c -> scores[step * decoder.size + c] = 0.9f }
        val found = decoder.decode(scores)
        assertEquals("aa b", found.text)
        assertEquals(0.9f, found.confidence, 1e-4f)
    }

    @Test
    fun regionsAreGrownAndWeakOnesDropped() {
        val width = 40
        val map = FloatArray(width * 20)
        for (y in 4 until 10) for (x in 5 until 25) map[y * width + x] = 0.9f
        for (y in 14 until 18) for (x in 5 until 25) map[y * width + x] = 0.4f
        val found = TextRegions.find(map, width, 20)
        // 20 x 6 grows by 20*6*1.5/52 = 3 on every side.
        assertEquals(listOf(Region(2, 1, 28, 13)), found)
    }
}
