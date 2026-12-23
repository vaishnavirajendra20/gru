package com.gru.app.core.retrieval

import org.junit.Assert.assertEquals
import org.junit.Test

class DraftAnswerTest {
    @Test
    fun theAnswerIsReadFromAReplyThatIsStillBeingWritten() {
        assertEquals("", draftAnswer("""{"ans"""))
        assertEquals("A cell is", draftAnswer("""{"answer": "A cell is"""))
        assertEquals("""Called "living".""", draftAnswer("""{"answer":"Called \"living\".","notFound":false}"""))
        assertEquals("One\nTwo", draftAnswer("""{"answer":"One\nTwo"""))
    }
}
