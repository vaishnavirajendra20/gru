package com.gru.app.feature.reader

import com.gru.app.core.database.NoteBlockStore
import com.gru.app.core.database.NotebookStore
import com.gru.app.core.database.append
import com.gru.app.core.database.create
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.NoteBlock
import com.gru.app.core.model.Notebook
import com.gru.app.core.model.SourceLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** Something on its way into a notebook: words with where they are from, and the student's own note on them if any. */
data class Saving(
    val kind: BlockKind,
    val text: String,
    val link: SourceLink,
    val note: String = "",
)

/** "Save to notebook" from the reader (plan T4.5.3, T4.6.1): it goes to the end of the chosen notebook. */
class ReaderNotes(
    private val notebooks: NotebookStore,
    private val blocks: NoteBlockStore,
    private val scope: CoroutineScope,
    private val newId: () -> String,
) {
    private val waiting = MutableStateFlow<Saving?>(null)

    /** Set while the student is choosing a notebook. */
    val pending: StateFlow<Saving?> = waiting.asStateFlow()

    val shelf = notebooks.notebooks()

    private val done = Channel<String>(Channel.CONFLATED)

    /** Names of notebooks something was just saved to. */
    val saved = done.receiveAsFlow()

    fun offer(saving: Saving) {
        waiting.value = saving
    }

    fun cancel() {
        waiting.value = null
    }

    fun saveTo(notebook: Notebook) {
        val saving = waiting.value ?: return
        waiting.value = null
        scope.launch {
            add(notebook, saving)
            done.send(notebook.name)
        }
    }

    fun saveToNew(name: String) {
        val saving = waiting.value ?: return
        if (name.isBlank()) return
        waiting.value = null
        scope.launch {
            val notebook = notebooks.create(name.trim(), null, newId)
            add(notebook, saving)
            done.send(notebook.name)
        }
    }

    private suspend fun add(
        notebook: Notebook,
        saving: Saving,
    ) {
        val page = notebooks.pages(notebook.id).first().lastOrNull() ?: return
        val copied = NoteBlock(newId(), page.id, 0, saving.kind, saving.text, link = saving.link)
        val note = saving.note.takeIf(String::isNotBlank)?.let { NoteBlock(newId(), page.id, 0, BlockKind.TEXT, it) }
        blocks.append(page.id, listOfNotNull(copied, note))
    }
}
