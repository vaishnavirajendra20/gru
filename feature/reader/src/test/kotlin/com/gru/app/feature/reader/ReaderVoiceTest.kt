package com.gru.app.feature.reader

import com.gru.app.core.model.SourceRef
import com.gru.app.core.model.StudyAction
import com.gru.app.core.retrieval.GroundedResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderVoiceTest {
    private val source = SourceRef("d", "Mechanics", 2, emptyList())
    private var selection: Selection? = null

    private fun TestScope.voice(): Pair<ReaderVoice, ReaderChat> {
        val chat = ReaderChat(this) { GroundedResult.NotInFiles(byModel = false, passages = emptyList()) }
        val actions = ChatDispatcher(chat) { true }
        return ReaderVoice(this, chat, actions, { selection }) { source to "The whole page." } to chat
    }

    @Test
    fun `an order acts on the selected words, or else on the page`() =
        runTest {
            val (voice, chat) = voice()
            voice.heard("Explain this.")
            advanceUntilIdle()
            assertEquals(
                StudyAction.EXPLAIN to "The whole page.",
                chat.turns.value
                    .last()
                    .let { it.action to it.about },
            )
            selection = Selection("momentum", source)
            voice.heard("Summarise this")
            advanceUntilIdle()
            assertEquals(
                StudyAction.SUMMARIZE to "momentum",
                chat.turns.value
                    .last()
                    .let { it.action to it.about },
            )
        }

    @Test
    fun `a question goes in the box and takes the selection only when it points at it`() =
        runTest {
            selection = Selection("momentum", source)
            val (voice, chat) = voice()
            voice.heard("What is energy?")
            assertNull(chat.about.value)
            chat.draft = ""
            voice.heard("Why does this matter?")
            assertEquals("Why does this matter?", chat.draft)
            assertEquals("momentum", chat.about.value)
            assertEquals(0, chat.turns.value.size)
            voice.heard("Send it")
            advanceUntilIdle()
            assertEquals(
                "Why does this matter?" to "momentum",
                chat.turns.value
                    .last()
                    .let { it.question to it.about },
            )
            assertEquals("", chat.draft)
        }
}
