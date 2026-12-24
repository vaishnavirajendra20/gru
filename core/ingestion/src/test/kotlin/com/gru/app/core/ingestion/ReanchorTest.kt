package com.gru.app.core.ingestion

import com.gru.app.core.model.AnnotationType
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.HighlightColour
import com.gru.app.core.model.PageAnnotation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReanchorTest {
    private fun laid(text: String) = PageText(printedChars(text))

    /** An annotation on the [nth] (from 0) appearance of [words] in [text]. */
    private fun mark(
        text: String,
        words: String,
        page: Int = 1,
        nth: Int = 0,
    ): PageAnnotation {
        val laid = laid(text)
        val range = laid.find(words)[nth]
        return PageAnnotation(
            "a",
            "d",
            1,
            page,
            AnnotationType.HIGHLIGHT,
            HighlightColour.GREEN,
            laid.boxes(range),
            laid.text(range),
            laid.before(range),
            laid.after(range),
            note = "kept",
        )
    }

    private fun move(
        annotation: PageAnnotation,
        vararg pages: String,
    ) = runBlocking {
        reanchor(annotation, 2, pages.mapIndexed { i, text -> DocumentPage("d", i + 1, text) }) { laid(pages[it - 1]) }
    }

    @Test
    fun wordsAreFoundAfterPagesAreInsertedBeforeThem() {
        val page = "Osmosis moves water through a membrane."
        val moved = move(mark(page, "water"), "A new first page about water.", "Another.", page)!!
        assertEquals(3 to 2, moved.page to moved.version)
        assertEquals(laid(page).boxes(laid(page).find("water").single()), moved.boxes)
        assertEquals("kept", moved.note)
    }

    @Test
    fun theSameWordsTwiceAreToldApartByWhatIsAroundThem() {
        val page = "Red cells carry oxygen.\nWhite cells fight germs."
        val second = mark(page, "cells", nth = 1)
        val changed = "A heading\nRed cells carry oxygen.\nWhite cells fight germs."
        assertEquals(laid(changed).boxes(laid(changed).find("cells")[1]), move(second, changed)!!.boxes)
    }

    @Test
    fun aShortWordInNewSurroundingsIsNotGuessed() {
        assertNull(move(mark("Red cells carry oxygen.", "cells"), "Prison cells were cold and dark."))
    }

    @Test
    fun aLongPassageIsFoundEvenWhenEverythingAroundItChanged() {
        val words = "the powerhouse of the cell is the mitochondrion"
        assertEquals(1, move(mark("Recall that $words, always.", words), "Note: $words!")!!.page)
    }

    @Test
    fun wordsThatAreGoneAreNotFound() {
        assertNull(move(mark("Red cells carry oxygen.", "oxygen"), "Red cells carry iron."))
    }

    @Test
    fun aPointPicksTheAnnotationOnItsWords() {
        val annotation = mark("Red cells carry oxygen.", "cells")
        val box = annotation.boxes.single()
        assertEquals(true, annotation.contains((box.left + box.right) / 2, (box.top + box.bottom) / 2))
        assertEquals(false, annotation.contains(box.left, box.bottom + 0.1f))
    }
}
