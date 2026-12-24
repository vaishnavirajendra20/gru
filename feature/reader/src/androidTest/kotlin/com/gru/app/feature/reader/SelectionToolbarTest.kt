package com.gru.app.feature.reader

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.gru.app.core.model.AnnotationType
import com.gru.app.core.model.HighlightColour
import com.gru.app.core.model.StudyAction
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SelectionToolbarTest {
    @get:Rule
    val compose = createComposeRule()

    private val chosen = mutableListOf<Choice>()

    private fun show(compact: Boolean) = compose.setContent { MaterialTheme { SelectionToolbar(compact) { chosen += it } } }

    private fun press(label: String) = compose.onNodeWithText(label).assertIsDisplayed().performClick()

    @Test
    fun aWideBarShowsEveryActionAndKeepsMarkingUnderMore() {
        show(compact = false)
        listOf("Explain", "Expand", "Shorten", "Ask AI", "Test", "Visualize").forEach(::press)
        assertEquals(StudyAction.entries.take(6).map(Choice::Study), chosen)
        chosen.clear()
        press("More")
        press("Highlight in Green")
        press("More")
        press("Add note")
        assertEquals(listOf(Choice.Paint(AnnotationType.HIGHLIGHT, HighlightColour.GREEN), Choice.Note), chosen)
    }

    @Test
    fun aNarrowBarKeepsTheOtherActionsUnderMore() {
        show(compact = true)
        compose.onNodeWithText("Test").assertDoesNotExist()
        press("Shorten")
        press("More")
        press("Visualize")
        assertEquals(listOf(Choice.Study(StudyAction.SHORTEN), Choice.Study(StudyAction.VISUALIZE)), chosen)
    }
}
