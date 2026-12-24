package com.gru.app.feature.notebook

import com.gru.app.core.storage.NoteJournal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class AutosaveTest {
    @get:Rule val folder = TemporaryFolder()

    private val saved = mutableListOf<String>()

    @Test
    fun savesOnceAfterAPauseWithTheLastWords() =
        runTest {
            val journal = NoteJournal(folder.root)
            val autosave = Autosave(journal, this, { id, text -> saved += "$id=$text" }, { id, title -> saved += "$id:$title" })
            autosave.text("b", "O")
            advanceTimeBy(500)
            autosave.text("b", "Osmosis")
            autosave.title("p", "Cells")
            assertEquals(emptyList<String>(), saved)
            advanceUntilIdle()
            assertEquals(setOf("b=Osmosis", "p:Cells"), saved.toSet())
            assertEquals(2, saved.size)
            assertEquals(emptyMap<String, String>(), journal.all())
        }

    @Test
    fun aKilledAppsWordsAreSavedByTheNextOne() =
        runTest {
            // The first app is gone before its pause ends: only the journal it wrote is left.
            NoteJournal(folder.root).put("block-b", "not yet saved")
            folder.newFile("block-c.part").writeText("half written")
            Autosave(NoteJournal(folder.root), this, { id, text -> saved += "$id=$text" }, { _, _ -> }).flush()
            assertEquals(listOf("b=not yet saved"), saved)
        }

    @Test
    fun wordsTypedDuringASaveAreKept() =
        runTest {
            val journal = NoteJournal(folder.root)
            journal.put("block-b", "old")
            val autosave = Autosave(journal, this, { _, _ -> journal.put("block-b", "newer") }, { _, _ -> })
            autosave.flush()
            assertEquals(mapOf("block-b" to "newer"), journal.all())
        }

    @Test
    fun withNoRoomForTheJournalTheWordsStillReachTheDatabase() =
        runTest {
            // A file where the journal's folder should be, so that nothing can be written in it.
            val journal = NoteJournal(folder.newFile("full"))
            Autosave(journal, this, { id, text -> saved += "$id=$text" }, { _, _ -> }).text("b", "Osmosis")
            advanceUntilIdle()
            assertEquals(listOf("b=Osmosis"), saved)
        }
}
