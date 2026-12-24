package com.gru.app.feature.reader

import androidx.compose.runtime.mutableStateOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatPlaceTest {
    private val open = mutableStateOf(true)
    private val height = mutableStateOf(SheetHeight.PEEK)
    private val side = mutableStateOf(Side.NOTES)

    private fun place(wide: Boolean) = ChatPlace(wide, open, height, side)

    @Test
    fun anOpenPanelStaysOpenAsTheWindowNarrowsAndWidens() {
        place(wide = false).follow()
        assertEquals(SheetHeight.HALF, height.value)
        assertEquals(Side.NOTES, side.value)

        open.value = false
        place(wide = true).follow()
        assertTrue(open.value)
    }

    @Test
    fun askingBringsTheTutorBackButReopeningKeepsWhatWasThere() {
        open.value = false
        place(wide = true).toggle()
        assertEquals(Side.NOTES, side.value)

        place(wide = true).beside()
        assertEquals(Side.TUTOR, side.value)
    }

    @Test
    fun theDividerGoesToAFoldOnlyWhereBothSidesStayUsable() {
        assertEquals(0.5f, hingeShare(600, 100f, 1000f, 0.35f..0.7f))
        assertNull(hingeShare(200, 100f, 1000f, 0.35f..0.7f))
        assertNull(hingeShare(600, 0f, 0f, 0.35f..0.7f))
    }
}
