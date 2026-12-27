package com.gru.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.TestStore
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentState
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val TITLE = "Stage 7 gate notes"
private const val WAIT = 120_000L
private val PASSAGES =
    listOf(
        "Inertia is the tendency of a body to resist any change in its state of rest or of uniform motion. " +
            "Mass is a measure of the inertia of a body.",
        "Momentum is the product of the mass of a body and its velocity. " +
            "The total momentum of an isolated system stays constant because the internal forces cancel in pairs.",
        "Work is done when a force moves its point of application in the direction of the force. " +
            "Power is the rate at which work is done.",
        "Refraction is the change in direction of light when it passes from one medium into another. " +
            "Light bends towards the normal when it enters a denser medium.",
        "Current is the rate of flow of electric charge. " +
            "Resistance is the opposition of a conductor to the flow of current.",
    )

/**
 * The Stage 7 checkpoint on the running app, which has no network permission: make a test from one's own file, answer
 * it, read what was wrong, and find it again after the screen is made anew.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class Stage7GateTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val documents = DocumentStore.open(context)
    private val tests = TestStore.open(context)
    private val id = "stage7-gate"

    @Before
    fun addAFile() =
        runBlocking {
            documents.delete(id)
            documents.insert(Document(id, TITLE, "0".repeat(64), 1, System.currentTimeMillis(), DocumentState.READY, PASSAGES.size))
            documents.replaceChunks(
                id,
                PASSAGES.mapIndexed { index, text -> DocumentChunk(id, index + 1, index, null, text, "$id-$index") },
            )
        }

    @After
    fun removeIt() =
        runBlocking {
            tests.tests().filter { it.title == TITLE }.forEach { tests.deleteTest(it.id) }
            documents.delete(id)
        }

    private fun tap(text: String) {
        rule.onNodeWithText(text).performScrollTo().performClick()
        rule.waitForIdle()
    }

    private fun await(text: String) =
        rule.waitUntil(WAIT) {
            rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }

    private fun inList(text: String) {
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text, substring = true))
    }

    @Test
    fun aTestFromOnesOwnFileIsMarkedSavedAndFoundAgain() {
        rule.onNode(hasText("Tests") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)).performClick()
        await("Testbook")
        rule.onNodeWithText("New test").performClick()
        await("Test me on")
        inList(TITLE)
        rule.onNodeWithText(TITLE).performClick()
        inList("Make the test")
        rule.onNodeWithText("Make the test").performClick()
        await("Question 1 of")

        val test = runBlocking { tests.tests().first { it.title == TITLE } }
        assertTrue("only ${test.questions.size}", test.questions.size >= 3)
        // The first answered rightly, the second wrongly, the rest left.
        val first = test.questions[0]
        tap(first.options[first.correct!!])
        tap("Next")
        val second = test.questions[1]
        tap(second.options[(second.correct!! + 1) % second.options.size])
        tap("Submit")
        // A second tap straight after the first is ignored, as a double tap would be.
        android.os.SystemClock.sleep(600)
        tap("Submit now")

        await("Hide marks")
        inList("You wrote")
        val attempt = runBlocking { tests.attempts(test.id).single() }
        assertTrue(attempt.submittedAt != null && attempt.evaluations.size == test.questions.size)
        assertTrue(attempt.marks in 1 until attempt.outOf)

        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        // Still on the result; back to the shelf and in again.
        inList("Back")
        rule.onNodeWithText("Back").performClick()
        await("See result")
        rule
            .onAllNodesWithText("See result", substring = true)
            .onFirst()
            .performScrollTo()
            .performClick()
        await("Hide marks")
    }
}
