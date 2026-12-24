package com.gru.app.feature.reader

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Two fingers over a scrolling list: it zooms, and the list stays where it was. */
class ZoomTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun pinchingZoomsWithoutScrolling() {
        var zoom = 1f
        val list = LazyListState()
        compose.setContent {
            LazyColumn(Modifier.fillMaxSize().pinchToZoom { zoom *= it }.testTag("pages"), state = list) {
                items(100) { Text("Line $it") }
            }
        }
        compose.onNodeWithTag("pages").performTouchInput {
            pinch(center - Offset(0f, 50f), center - Offset(0f, 250f), center + Offset(0f, 50f), center + Offset(0f, 250f))
        }
        compose.waitForIdle()
        assertTrue("zoom $zoom", zoom > 2f)
        assertEquals(0, list.firstVisibleItemIndex)

        compose.onNodeWithTag("pages").performTouchInput {
            pinch(center - Offset(0f, 250f), center - Offset(0f, 50f), center + Offset(0f, 250f), center + Offset(0f, 50f))
        }
        compose.waitForIdle()
        assertTrue("zoom $zoom", zoom < 1.5f)
    }
}
