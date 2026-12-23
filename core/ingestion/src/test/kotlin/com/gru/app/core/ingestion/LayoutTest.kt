package com.gru.app.core.ingestion

import com.gru.app.core.model.BlockType
import com.gru.app.core.model.DocumentPage
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.tan

class LayoutTest {
    private fun line(
        text: String,
        left: Float,
        top: Float,
        width: Float = 0.3f,
    ) = TextLine(text, left, top, left + width, top + 0.02f)

    @Test
    fun brokenWordsAndLigaturesAreRepaired() {
        assertEquals("The first example fits.", TextCleanup.repair("The \uFB01rst exam-\nple \uFB01ts."))
        assertEquals("From 1990-\n1995 and x\u00B2.", TextCleanup.repair("From 1990-\n1995 and x\u00B2."))
    }

    @Test
    fun runningHeadersAndPageNumbersAreLeftOut() {
        val pages = (1..4).map { DocumentPage("d", it, "Physics, Year 9\nTopic $it starts here.\nIt ends here $it$it.\nPage $it") }
        val kept = TextCleanup.withoutRunningLines(pages)
        assertEquals("Topic 3 starts here.\nIt ends here 33.", kept[2].text)
        assertEquals(pages.take(2), TextCleanup.withoutRunningLines(pages.take(2)))
    }

    @Test
    fun twoColumnsAreReadOneAfterTheOtherBelowTheirTitle() {
        val lines =
            listOf(line("A title across the whole page", 0.1f, 0.05f, 0.8f)) +
                (1..3).flatMap {
                    listOf(
                        line("left column sentence number $it", 0.1f, 0.1f * it + 0.1f, 0.35f),
                        line("right column sentence number $it", 0.55f, 0.1f * it + 0.1f, 0.35f),
                    )
                }
        val text = PageLayout.analyse(lines).text.lines()
        assertEquals("A title across the whole page", text[0])
        assertEquals((1..3).map { "left column sentence number $it" }, text.subList(1, 4))
        assertEquals((1..3).map { "right column sentence number $it" }, text.subList(4, 7))
    }

    @Test
    fun rowsOfShortCellsThatLineUpAreATable() {
        val cells = listOf(listOf("Metal", "Density"), listOf("Iron", "7.9"), listOf("Lead", "11.3"))
        val lines =
            cells.flatMapIndexed {
                row,
                pair,
                ->
                pair.mapIndexed { i, text -> line(text, 0.1f + i * 0.5f, 0.1f * row + 0.1f, 0.1f) }
            }
        val found = PageLayout.analyse(lines)
        assertEquals("Metal Density\nIron 7.9\nLead 11.3", found.text)
        assertEquals(BlockType.TABLE, found.blocks.single().type)
        assertEquals("Metal\tDensity\nIron\t7.9\nLead\t11.3", found.blocks.single().text)
    }

    @Test
    fun aLineOfMathsIsMarkedAsAFormulaAndASentenceIsNot() {
        val found =
            PageLayout.analyse(
                listOf(
                    line("Density = mass \u00F7 volume", 0.1f, 0.1f),
                    line("The answer = what every student should check before writing", 0.1f, 0.2f, 0.8f),
                ),
            )
        assertEquals(listOf("Density = mass \u00F7 volume"), found.blocks.filter { it.type == BlockType.FORMULA }.map { it.text })
    }

    @Test
    fun charactersAreJoinedIntoWordsAndSplitAtWideGaps() {
        fun glyph(
            char: String,
            left: Float,
        ) = Glyph(char, left, 0.1f, left + 0.01f, 0.12f)
        val glyphs = listOf(glyph("a", 0.1f), glyph("b", 0.11f), glyph("c", 0.13f), glyph("d", 0.5f))
        assertEquals(listOf("ab c", "d"), PageLayout.lines(glyphs).map { it.text })
    }

    @Test
    fun theLeanOfLinesIsFound() {
        val width = 200
        val height = 200
        val slope = tan(Math.toRadians(3.0))
        val grey = IntArray(width * height) { if (((it / width - (it % width) * slope).toInt() + 400) % 20 < 3) 0 else 255 }
        assertEquals(3f, ImagePrep.skew(grey, width), 0.5f)
        assertEquals(0f, ImagePrep.skew(IntArray(width * height) { 255 }, width), 0f)
        assertEquals(null, ImagePrep.levels(IntArray(100) { if (it < 50) 0 else 255 }))
        assertEquals(100 to 180, ImagePrep.levels(IntArray(100) { if (it < 50) 100 else 180 }))
    }
}
