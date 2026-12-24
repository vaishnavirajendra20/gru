package com.gru.app.core.ingestion

import com.gru.app.core.model.PageBox
import org.junit.Assert.assertEquals
import org.junit.Test

class PassageMatchTest {
    /** Each string is a printed line 0.1 high; each character is 0.01 wide. */
    private fun page(vararg lines: String) =
        lines.flatMapIndexed { row, line ->
            line.mapIndexed { column, c ->
                PageChar(c.toString(), PageBox(column * 0.01f, row * 0.1f, (column + 1) * 0.01f, row * 0.1f + 0.05f))
            }
        }

    @Test
    fun aPassageOverTwoLinesGivesABoxForEachLine() {
        val boxes = PassageMatch.boxes(page("Title", "A cell is the", "unit of life."), "A cell is the\nunit of life.")
        assertEquals(listOf(0.1f, 0.2f), boxes.map { it.top })
        assertEquals(0f, boxes.first().left)
        assertEquals(0.13f, boxes.first().right, 0.001f)
    }

    @Test
    fun ligaturesMatchPlainLetters() {
        assertEquals(1, PassageMatch.boxes(page("\uFB01eld"), "field").size)
    }

    @Test
    fun aPassageThatIsNotOnThePageGivesNothing() {
        assertEquals(emptyList<PageBox>(), PassageMatch.boxes(page("A cell"), "An atom"))
        assertEquals(emptyList<PageBox>(), PassageMatch.boxes(page("A cell"), "  "))
    }
}
