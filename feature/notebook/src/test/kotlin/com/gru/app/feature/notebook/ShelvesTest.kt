package com.gru.app.feature.notebook

import androidx.compose.ui.graphics.luminance
import com.gru.app.core.model.Folder
import com.gru.app.core.model.Notebook
import com.gru.app.ui.common.COVERS
import com.gru.app.ui.common.LETTERING
import com.gru.app.ui.common.coverOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShelvesTest {
    private val folders = listOf(Folder("p", "Physics"), Folder("m", "Maths"))
    private val notebooks = listOf(Notebook("1", "Loose"), Notebook("2", "Waves", "p"), Notebook("3", "Lost", "removed"))

    private fun shown(chosen: String?) = shelvesOf(notebooks, folders, chosen).map { row -> row.folderId to row.notebooks.map { it.id } }

    @Test
    fun everyNotebookStandsOnExactlyOneShelf() {
        assertEquals(listOf(null to listOf("1", "3"), "p" to listOf("2"), "m" to emptyList()), shown(null))
        assertEquals(listOf("p" to listOf("2")), shown("p"))
    }

    @Test
    fun theLetteringCanBeReadOnEveryCover() {
        COVERS.forEach { cover ->
            val ratio = (LETTERING.luminance() + 0.05f) / (cover.luminance() + 0.05f)
            assertTrue("$cover $ratio", ratio >= 4.5f)
        }
        assertEquals(coverOf("abc"), coverOf("abc"))
    }
}
