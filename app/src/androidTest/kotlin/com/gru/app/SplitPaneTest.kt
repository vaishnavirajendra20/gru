package com.gru.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gru.app.navigation.SplitPane
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SplitPaneTest {
    @get:Rule
    val rule = createComposeRule()

    private var width by mutableStateOf(800.dp)

    @Composable
    private fun Counter(name: String) {
        var count by rememberSaveable { mutableIntStateOf(0) }
        TextButton(onClick = { count++ }) { Text("$name $count") }
    }

    @Composable
    private fun Panes(at: Dp) {
        Box(Modifier.requiredSize(at, 700.dp)) { SplitPane(side = { Counter("side") }) { Counter("main") } }
    }

    private fun bounds(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot()

    @Test
    fun sideBySideWhenWideAndOneOverTheOtherWhenNarrow() {
        rule.setContent { Panes(width) }
        assertTrue(bounds("side 0").left > bounds("main 0").right)

        width = 400.dp
        rule.waitForIdle()
        assertTrue(bounds("side 0").top > bounds("main 0").bottom)
    }

    @Test
    fun whatIsInThePanesSurvivesAResizeAndARecreation() {
        val restoration = StateRestorationTester(rule)
        restoration.setContent { Panes(width) }
        rule.onNodeWithText("main 0").performClick()
        rule.onNodeWithText("side 0").performClick()

        width = 400.dp
        rule.waitForIdle()
        rule.onNodeWithText("main 1").assertExists()
        rule.onNodeWithText("side 1").assertExists()

        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("main 1").assertExists()
        rule.onNodeWithText("side 1").assertExists()
    }
}
