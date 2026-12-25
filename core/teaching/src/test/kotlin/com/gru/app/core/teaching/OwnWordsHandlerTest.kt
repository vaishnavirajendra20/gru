package com.gru.app.core.teaching

import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.model.SourceRef
import com.gru.app.core.model.StudyAction
import com.gru.app.core.retrieval.GroundedResult
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class OwnWordsHandlerTest {
    private val files = ActionEvent.Done(GroundedResult.Guided("from files", 0))
    private var passage = ""
    private val handler =
        OwnWordsHandler({ flowOf(files) }) { _, passages ->
            passage = passages.single().chunk.text
            GroundedResult.Guided("from writing", 0)
        }

    private fun context(preferences: Map<String, String>) =
        ActionContext(
            ActionRequest(
                StudyAction.SUMMARIZE,
                SourceRef("n", "Notes", 1, emptyList()),
                "osmosis moves water",
                "",
                preferences = preferences,
            ),
            RetrievalScope(emptySet()),
        )

    @Test
    fun theStudentsWritingIsSummarisedFromItselfAndOtherRequestsFromFiles() =
        runTest {
            val own = handler.handle(context(mapOf(OWN_WRITING to "true"))).toList()

            assertEquals(listOf(ActionEvent.Done(GroundedResult.Guided("from writing", 0))), own)
            assertEquals("osmosis moves water", passage)
            assertEquals(listOf(files), handler.handle(context(emptyMap())).toList())
        }
}
