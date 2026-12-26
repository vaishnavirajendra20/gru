package com.gru.app

import android.view.KeyEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The automated part of docs/accessibility/CHECKLIST.md, over every screen the rail or bar leads to. */
@RunWith(AndroidJUnit4::class)
class AccessibilityTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val places = listOf("Home", "Library", "Notes", "Tutor", "Tests", "Settings")

    private fun go(place: String) {
        // The bar or rail entry, not a heading or button of the same name on the screen.
        rule.onNode(hasText(place) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)).performClick()
        rule.waitForIdle()
    }

    private fun named(node: SemanticsNode): Boolean =
        node.config
            .getOrNull(SemanticsProperties.Text)
            .orEmpty()
            .isNotEmpty() ||
            node.config
                .getOrNull(SemanticsProperties.ContentDescription)
                .orEmpty()
                .isNotEmpty() ||
            node.config.getOrNull(SemanticsProperties.EditableText) != null

    private fun problems(place: String): List<String> {
        val least = with(rule.density) { 48.dp.toPx() } - 1
        return rule
            .onAllNodes(hasClickAction())
            .fetchSemanticsNodes()
            .flatMap { node ->
                val size = node.touchBoundsInRoot
                listOfNotNull(
                    "$place: a control has no name".takeUnless { named(node) },
                    // Nodes scrolled out of sight have no touch area to measure.
                    "$place: ${node.config.getOrNull(SemanticsProperties.Text)} is under 48 dp"
                        .takeIf { size.height > 0 && size.width > 0 && (size.height < least || size.width < least) },
                )
            }
    }

    @Test
    fun everyControlHasANameAndRoomForAFinger() {
        val found =
            places.flatMap { place ->
                go(place)
                problems(place)
            }
        assertEquals(emptyList<String>(), found)
    }

    @Test
    fun everyScreenHasAHeading() {
        val missing =
            places.filter { place ->
                go(place)
                rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).fetchSemanticsNodes().isEmpty()
            }
        assertEquals(emptyList<String>(), missing)
    }

    @Test
    fun controlWithANumberGoesToThatPlace() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val now = android.os.SystemClock.uptimeMillis()
        val pressed =
            KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_7, 0, KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON)
        instrumentation.sendKeySync(pressed)
        instrumentation.sendKeySync(KeyEvent.changeAction(pressed, KeyEvent.ACTION_UP))
        rule.waitForIdle()
        rule.onNodeWithText("High contrast").assertExists()
    }
}
