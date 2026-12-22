package com.gru.app.core.retrieval

import org.junit.Assert.assertEquals
import org.junit.Test

class MatchExpressionTest {
    private fun match(query: String) = KeywordRetriever.matchExpression(query)

    @Test
    fun questionWordsAreLeftOut() {
        assertEquals("\"net\" OR \"force\"", match("What is the Net Force?"))
    }

    @Test
    fun quotedTextIsAPhrase() {
        assertEquals("\"net force\"", match("\"net force\""))
    }

    @Test
    fun syntaxCharactersCannotBreakTheQuery() {
        assertEquals("\"x\" OR \"y\" OR \"near\"", match("x* -y (NEAR: \""))
        assertEquals(null, match("?! --"))
    }
}
