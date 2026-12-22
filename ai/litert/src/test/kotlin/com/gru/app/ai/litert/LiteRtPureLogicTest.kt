package com.gru.app.ai.litert

import com.gru.app.core.model.AppError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiteRtPureLogicTest {
    private fun run(
        stops: List<String>,
        vararg pieces: String,
    ): Pair<String, Boolean> {
        val filter = StopSequences(stops)
        val shown = pieces.joinToString("") { filter.accept(it) } + filter.flush()
        return shown to filter.stopped
    }

    @Test
    fun cutsAtAStopSequenceSplitAcrossPieces() {
        assertEquals("Answer. " to true, run(listOf("###"), "Answer. #", "##", " more"))
    }

    @Test
    fun keepsTextThatOnlyLookedLikeAStop() {
        val (shown, stopped) = run(listOf("###"), "a #", "1 b ##")
        assertEquals("a #1 b ##", shown)
        assertFalse(stopped)
    }

    @Test
    fun cutsAtTheEarliestOfSeveralStops() {
        val (shown, stopped) = run(listOf("END", "Q:"), "x Q: y END")
        assertEquals("x ", shown)
        assertTrue(stopped)
    }

    @Test
    fun errorsAreNamedByCauseThenByStage() {
        assertEquals(AppError.OutOfMemory, errorFor(RuntimeException("Failed to allocate 1 GB"), true))
        assertEquals(AppError.OutOfMemory, errorFor(OutOfMemoryError(), false))
        assertEquals(AppError.ModelIncompatible, errorFor(UnsatisfiedLinkError("x"), true))
        assertEquals(AppError.ModelCorrupt, errorFor(RuntimeException("bad file"), true))
        assertEquals(AppError.Unknown, errorFor(RuntimeException("boom"), false))
    }
}
