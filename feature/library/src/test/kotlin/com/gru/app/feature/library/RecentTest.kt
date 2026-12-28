package com.gru.app.feature.library

import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.ReadingProgress
import org.junit.Assert.assertEquals
import org.junit.Test

class RecentTest {
    private val documents =
        listOf(
            Document("a", "Mechanics", "1", 10, 1, DocumentState.READY, pageCount = 40),
            Document("b", "Chemistry", "2", 10, 2, DocumentState.READY, pageCount = 12),
            Document("c", "Half imported", "3", 10, 3, DocumentState.IMPORTING),
        )

    @Test
    fun theLastOpenedComesFirstAndWhatIsNotThereIsLeftOut() {
        val progress =
            listOf(
                ReadingProgress("c", 1, 400),
                ReadingProgress("b", 3, 300),
                ReadingProgress("gone", 2, 200),
                ReadingProgress("a", 7, 100),
            )
        assertEquals(listOf("b" to 3, "a" to 7), recentlyRead(documents, progress).map { it.document.id to it.page })
    }
}
