package com.gru.app.core.common

import com.gru.app.core.model.AppError
import org.junit.Assert.assertEquals
import org.junit.Test

class ContentFreeLoggerTest {
    private val lines = mutableListOf<String>()
    private val logger = ContentFreeLogger { lines += it }

    @Test
    fun writesCodesNumbersAndErrorNames() {
        logger.event("import.failed", id = "ab-12", numbers = mapOf("pages" to 3L), error = AppError.ParseFailed)
        assertEquals("import.failed id=ab-12 pages=3 error=ParseFailed", lines.single())
    }

    @Test
    fun redactsAnythingThatLooksLikeText() {
        logger.event("What is a mole?", id = "My secret answer", numbers = mapOf("Page one" to 1L))
        assertEquals("redacted id=redacted redacted=1", lines.single())
    }
}
