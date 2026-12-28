package com.gru.app.feature.dashboard

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.learning.MasteryState
import com.gru.app.core.learning.Reason
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.ImportJob
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.model.Notebook
import com.gru.app.core.model.ReadingProgress
import com.gru.app.core.retrieval.IndexStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class DashboardScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val books =
        listOf(
            Document("a", "Mechanics", "1", 10, 1, DocumentState.READY, pageCount = 40),
            Document("b", "Chemistry", "2", 10, 2, DocumentState.READY, pageCount = 12),
            Document("c", "Half imported", "3", 10, 3, DocumentState.IMPORTING),
        )

    private val content =
        dashboardOf(
            books,
            listOf(ImportJob("c", 1, "Optics.pdf", emptyList(), page = 3, total = 9)),
            listOf(ReadingProgress("a", 7, 100)),
            emptyList(),
            IndexStatus.Working(5, 20),
        ).copy(models = mapOf(ModelPurpose.LANGUAGE to Readiness.READY))

    private fun show(
        state: DashboardState,
        actions: DashboardActions = DashboardActions(),
        size: DpSize? = null,
    ) = compose.setContent {
        val body = @androidx.compose.runtime.Composable { MaterialTheme { DashboardContent(state, actions) } }
        if (size == null) body() else DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) { body() }
    }

    @Test
    fun theLibraryIsOrderedByWhatWasOpenedLast() {
        assertEquals(listOf("a", "b"), content.recent.map { it.id })
        assertEquals(Reading("a", "Mechanics", 7, 40), content.reading)
    }

    @Test
    fun loadingShowsProgress() {
        show(DashboardState.Loading)
        compose.onNodeWithTag("loading").assertIsDisplayed()
    }

    @Test
    fun aFailureCanBeTriedAgain() {
        var retried = false
        show(DashboardState.Failed, DashboardActions(retry = { retried = true }))
        compose.onNodeWithText("Try again").performClick()
        assertTrue(retried)
    }

    @Test
    fun anEmptyLibrarySaysWhatToDo() {
        show(DashboardState.Content())
        compose.onNodeWithText("Open a file and it will be here next time.").assertIsDisplayed()
        compose.onNodeWithTag("home").performScrollToNode(hasText("No files yet. Add one in My files."))
        compose.onNodeWithText("No files yet. Add one in My files.").assertIsDisplayed()
    }

    @Test
    fun theFileToGoOnWithOpens() {
        var opened = ""
        show(content, DashboardActions(open = { opened = it }))
        compose.onNodeWithText("Page 7 of 40").assertIsDisplayed()
        compose.onNodeWithText("Continue").performClick()
        assertEquals("a", opened)
    }

    @Test
    fun aTopicAndANotebookOpenFromHome() {
        var passage = ""
        var notebook = ""
        val study =
            StudyNow(
                topics = listOf(RevisionTopic("Inertia", Reason.MISTAKE, MasteryState.NEEDS_REVISION, "a", "at rest")),
                notebooks = listOf(Notebook("n", "Physics")),
            )
        val actions = DashboardActions(openSource = { id, words -> passage = "$id: $words" }, notebook = { notebook = it })
        compose.setContent { MaterialTheme { DashboardContent(content, actions, study = study) } }
        compose.onNodeWithTag("home").performScrollToNode(hasText("Inertia"))
        compose.onNodeWithText("Inertia").performClick()
        compose.onNodeWithTag("home").performScrollToNode(hasText("Physics"))
        compose.onNodeWithText("Physics").performClick()
        assertEquals("a: at rest", passage)
        assertEquals("n", notebook)
    }

    @Test
    fun portraitStacksTheSections() {
        show(content, size = DpSize(600.dp, 960.dp))
        val first = bounds(R.string.dashboard_continue)
        val second = bounds(R.string.dashboard_revision)
        assertTrue(second.top >= first.bottom)
        save("portrait")
    }

    @Test
    fun landscapePutsSectionsSideBySide() {
        show(content, size = DpSize(960.dp, 600.dp))
        val first = bounds(R.string.dashboard_revision)
        val second = bounds(R.string.dashboard_goals)
        assertEquals(first.top, second.top, 1f)
        assertTrue(second.left >= first.right)
        save("landscape")
    }

    private fun bounds(title: Int) = compose.onNodeWithTag("section$title").fetchSemanticsNode().boundsInRoot

    /** Kept in the test app's files for a person to look at; nothing compares them. */
    private fun save(name: String) {
        val folder = InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null)
        File(folder, "dashboard-$name.png").outputStream().use {
            compose
                .onRoot()
                .captureToImage()
                .asAndroidBitmap()
                .compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
