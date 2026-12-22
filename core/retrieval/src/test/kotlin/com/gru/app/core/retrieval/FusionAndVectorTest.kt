package com.gru.app.core.retrieval

import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.SearchHit
import org.junit.Assert.assertEquals
import org.junit.Test

class FusionAndVectorTest {
    private fun hit(
        position: Int,
        snippet: String = "",
    ) = SearchHit("t", DocumentChunk("d", 1, position, null, ""), snippet, 0.0)

    @Test
    fun aChunkInBothListsComesFirstAndKeepsTheKeywordSnippet() {
        val fused = HybridRetriever.fuse(listOf(hit(1), hit(2, "words")), listOf(hit(3), hit(2, "start")))
        assertEquals(2, fused.first().chunk.position)
        assertEquals("words", fused.first().snippet)
        assertEquals(3, fused.size)
    }

    @Test
    fun quantizingKeepsTheRange() {
        assertEquals(listOf<Byte>(127, -127, 0, 64), quantize(floatArrayOf(1f, -1f, 0f, 0.5f)).toList())
    }
}
