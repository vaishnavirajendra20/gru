package com.gru.app.ai.speech

import org.junit.Assert.assertEquals
import org.junit.Test

class SentencesTest {
    private fun read(
        text: String,
        from: Int = 0,
        longest: Int = 100,
    ) = sentences(text, from, longest).map { text.substring(it).trim() }

    @Test
    fun `text is cut at sentence ends and not at decimal points`() {
        assertEquals(listOf("It is 9.8 here.", "Why?", "So"), read("It is 9.8 here. Why? So"))
    }

    @Test
    fun `reading carries on from the middle and long runs break at spaces`() {
        assertEquals(listOf("two.", "Three."), read("One two. Three.", from = 4))
        assertEquals(listOf("aaa bbb", "ccc"), read("aaa bbb ccc", longest = 9))
    }
}
