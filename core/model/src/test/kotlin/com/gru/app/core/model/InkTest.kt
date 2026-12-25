package com.gru.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException
import kotlin.random.Random

class InkTest {
    private fun line(
        y: Float,
        from: Int = 0,
        to: Int = 10,
    ) = InkStroke(InkTool.PEN, 0xFF000000.toInt(), 2f, (from..to).map { InkPoint(it * 10f, y) })

    private fun any(random: Random) =
        InkStroke(
            InkTool.entries[random.nextInt(InkTool.entries.size)],
            random.nextInt(),
            random.nextFloat() * 20,
            List(random.nextInt(1, 30)) {
                InkPoint(random.nextFloat() * 1000, random.nextFloat() * 1414, random.nextFloat(), random.nextFloat(), it * 7)
            },
            random.nextLong(),
        )

    private fun stored(sheet: InkSheet) = ByteArrayOutputStream().also { InkFile.write(sheet, it) }.toByteArray()

    @Test
    fun whatIsStoredIsReadBackExactly() {
        val random = Random(1)
        repeat(50) {
            val sheet = InkSheet(List(random.nextInt(20)) { any(random) }, 1414f + it)
            assertEquals(sheet, InkFile.read(stored(sheet).inputStream()))
        }
    }

    @Test
    fun aCutShortOrForeignFileIsRefused() {
        val bytes = stored(InkSheet(listOf(line(5f))))
        assertThrows(IOException::class.java) { InkFile.read(bytes.copyOf(bytes.size - 3).inputStream()) }
        assertThrows(IOException::class.java) { InkFile.read("hello there".byteInputStream()) }
    }

    @Test
    fun aChangedByteIsNoticedAndAnOldFileIsStillRead() {
        val bytes = stored(InkSheet(listOf(line(5f))))
        bytes[bytes.size / 2] = (bytes[bytes.size / 2] + 1).toByte()
        assertThrows(IOException::class.java) { InkFile.read(bytes.inputStream()) }
        // Version 1: the header, one dot, and nothing after it.
        val old = ByteArrayOutputStream()
        DataOutputStream(old).apply {
            listOf(0x4752494B, 1).forEach(::writeInt)
            writeFloat(1414f)
            writeInt(1)
            writeByte(0)
            writeInt(-1)
            writeFloat(2f)
            writeLong(9)
            writeInt(1)
            repeat(4) { writeFloat(1f) }
            writeInt(0)
        }
        val dot = InkStroke(InkTool.PEN, -1, 2f, listOf(InkPoint(1f, 1f, 1f, 1f, 0)), 9)
        assertEquals(InkSheet(listOf(dot)), InkFile.read(old.toByteArray().inputStream()))
    }

    @Test
    fun whatIsRubbedOutOrMovedCanStillBeSeenAsItWasWritten() {
        val drawn = InkSheet(listOf(line(100f).copy(startedAt = 1), line(200f).copy(startedAt = 2)))
        val rubbed = InkEdit.keeping(drawn, drawn.copy(strokes = InkEdit.rub(drawn.strokes, listOf(InkPoint(50f, 100f)), 8f)))
        val moved = InkEdit.keeping(rubbed, InkEdit.move(rubbed, rubbed.strokes.indices.toSet(), 0f, 30f))
        assertEquals(drawn.strokes, InkEdit.original(moved).strokes)
        assertEquals(2, moved.past.size)
        assertEquals(moved, InkFile.read(stored(moved).inputStream()))
    }

    @Test
    fun theEraserTakesWholeStrokesAndRubbingTakesOnlyWhatItTouches() {
        val strokes = listOf(line(100f), line(200f))
        val across = listOf(InkPoint(50f, 80f), InkPoint(50f, 120f))
        assertEquals(listOf(strokes[1]), InkEdit.erase(strokes, across, 4f))
        val left = InkEdit.rub(strokes, across, 4f)
        assertEquals(3, left.size)
        assertTrue(left[0].points.last().x < 45f && left[1].points.first().x > 55f)
        assertEquals(strokes[1], left[2])
    }

    @Test
    fun theEraserCannotSlipBetweenTwoPointsThatAreFarApart() {
        val fast = InkStroke(InkTool.PEN, 0, 2f, listOf(InkPoint(0f, 0f), InkPoint(400f, 400f)))
        val across = listOf(InkPoint(300f, 100f), InkPoint(100f, 300f))
        assertEquals(emptyList<InkStroke>(), InkEdit.erase(listOf(fast), across, 4f))
        assertEquals(emptyList<InkStroke>(), InkEdit.erase(listOf(fast), listOf(InkPoint(200f, 202f)), 4f))
        assertEquals(listOf(fast), InkEdit.erase(listOf(fast), listOf(InkPoint(300f, 100f)), 4f))
        val left = InkEdit.rub(listOf(fast), across, 4f)
        assertEquals(listOf(InkPoint(0f, 0f), InkPoint(400f, 400f)), listOf(left[0].points.first(), left[1].points.last()))
    }

    @Test
    fun aLoopChoosesWhatIsMostlyInsideItAndMovingStaysOnTheSheet() {
        val sheet = InkSheet(listOf(line(100f), line(300f)))
        val loop = listOf(InkPoint(0f, 50f), InkPoint(200f, 50f), InkPoint(200f, 150f), InkPoint(0f, 150f))
        assertEquals(setOf(0), InkEdit.inside(sheet.strokes, loop))
        val moved = InkEdit.move(sheet, setOf(0), -500f, 10f)
        assertEquals(InkPoint(0f, 110f), moved.strokes[0].points.first())
        assertEquals(sheet.strokes[1], moved.strokes[1])
    }

    @Test
    fun strokesAtOneHeightMakeOneLine() {
        val strokes = listOf(line(300f), line(100f, 0, 3), line(101f, 5, 9))
        assertEquals(listOf(setOf(1, 2), setOf(0)), InkEdit.lines(strokes))
    }

    @Test
    fun undoingEverythingGivesAnEmptySheetAndRedoingGivesItBack() {
        val random = Random(2)
        repeat(30) {
            var history = InkHistory(InkSheet())
            repeat(random.nextInt(1, 40)) {
                val strokes = history.now.strokes
                val next = if (random.nextInt(4) == 0) strokes.drop(1) else strokes + any(random)
                history = history.change(history.now.copy(strokes = next))
            }
            val last = history.now
            while (history.canUndo) history = history.undo()
            assertEquals(InkSheet(), history.now)
            while (history.canRedo) history = history.redo()
            assertEquals(last, history.now)
        }
    }

    @Test
    fun aNewStrokeAfterUndoingForgetsWhatWasUndone() {
        val history = InkHistory(InkSheet()).change(InkSheet(listOf(line(1f)))).undo()
        assertFalse(history.change(InkSheet(listOf(line(2f)))).canRedo)
    }

    @Test
    fun theSvgHoldsEveryPoint() {
        val svg = InkSvg.write(InkSheet(listOf(line(5f), line(7f).copy(tool = InkTool.HIGHLIGHTER))))
        assertTrue(svg.startsWith("<svg") && svg.endsWith("</svg>"))
        (0..10).forEach { assertTrue("${it * 10f} 5.0" in svg && "${it * 10f} 7.0" in svg) }
    }
}
