package com.gru.app.ai.embedding

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class WordPieceTokenizerTest {
    private val tokenizer = WordPieceTokenizer(File("src/main/assets/minilm-vocab.txt").readLines())

    /** The expected ids come from the Hugging Face tokenizer of the model. */
    @Test
    fun matchesTheReferenceTokenizer() {
        val json = requireNotNull(javaClass.getResource("/tokenizer-cases.json")).readText()
        for (case in Json.parseToJsonElement(json).jsonArray.map { it.jsonObject }) {
            val text = case.getValue("text").jsonPrimitive.content
            val expected = case.getValue("ids").jsonArray.map { it.jsonPrimitive.int }
            assertEquals(text, expected, tokenizer.encode(text, 512).toList())
        }
    }

    @Test
    fun longTextKeepsTheEndMarker() {
        val ids = tokenizer.encode("cell ".repeat(100), 16)
        assertEquals(16, ids.size)
        assertEquals(tokenizer.encode("", 16).last(), ids.last())
    }
}
