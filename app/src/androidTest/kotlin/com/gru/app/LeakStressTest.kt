package com.gru.app

import android.os.Debug
import android.util.Log
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.navigation.Destination
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.lang.ref.WeakReference

private const val TAG = "LEAK"
private const val ROUNDS = 8
private const val WARM_UP = 2
private const val SLACK_MB = 40L
private const val SETTLE_MS = 300L

/**
 * Every main screen opened and the activity made anew, over and over (plan T11.4.3): the old activities have to be
 * let go, and memory has to stay level once the screens have all been built. Lines are printed to be read.
 */
@RunWith(AndroidJUnit4::class)
class LeakStressTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun memory(): Long {
        repeat(3) {
            Runtime.getRuntime().gc()
            Runtime.getRuntime().runFinalization()
            Thread.sleep(SETTLE_MS)
        }
        return Debug.getPss() / 1024
    }

    private fun open(destination: Destination) {
        val label = context.getString(destination.label)
        rule.onNode(hasText(label) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)).performClick()
        rule.waitForIdle()
    }

    @Test
    fun screensAndActivitiesAreLetGo() {
        val old = mutableListOf<WeakReference<MainActivity>>()
        var warm = 0L
        repeat(ROUNDS) { round ->
            // The narrow bar leaves some places to Home.
            Destination.entries.filter { it.inBar }.forEach(::open)
            open(Destination.entries.first())
            rule.activityRule.scenario.onActivity { old += WeakReference(it) }
            rule.activityRule.scenario.recreate()
            rule.waitForIdle()
            val now = memory()
            Log.i(TAG, "round ${round + 1}: $now MB")
            if (round == WARM_UP) warm = now
        }
        val last = memory()
        val kept = old.count { it.get() != null }
        Log.i(TAG, "activities still held: $kept of ${old.size}; memory $warm MB after warming up, $last MB at the end")
        assertTrue("$kept old activities are still held", kept <= 1)
        assertTrue("memory grew from $warm to $last MB", last - warm <= SLACK_MB)
    }
}
