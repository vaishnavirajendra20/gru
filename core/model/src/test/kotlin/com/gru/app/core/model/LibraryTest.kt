package com.gru.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryTest {
    private val folders = listOf(Folder("a", "Science"), Folder("b", "Physics", "a"), Folder("c", "Old", "b"))

    private fun document(
        id: String,
        state: DocumentState = DocumentState.READY,
    ) = Document(id, id, id, 1, 1, state)

    @Test
    fun aFolderCannotBeMovedIntoItself() {
        assertFalse(folders.canMove("a", "a"))
        assertFalse(folders.canMove("a", "c"))
        assertTrue(folders.canMove("c", "a"))
        assertTrue(folders.canMove("b", null))
    }

    @Test
    fun questionsUseWhatIsNotLeftOut() {
        val documents = listOf("new", "archived", "out", "deep", "filed").map { document(it) } + document("half", DocumentState.IMPORTING)
        val filings =
            listOf(
                Filing("archived", archived = true),
                Filing("out", excluded = true),
                Filing("deep", folderId = "c"),
                Filing("filed", folderId = "a"),
            ).associateBy { it.documentId }
        val withOldLeftOut = folders.map { if (it.id == "b") it.copy(excluded = true) else it }
        assertEquals(setOf("new", "filed"), included(documents, filings, withOldLeftOut))
        assertEquals(setOf("new", "deep", "filed"), included(documents, filings, folders))
    }
}
