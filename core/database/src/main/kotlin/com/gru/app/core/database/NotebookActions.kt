package com.gru.app.core.database

import com.gru.app.core.model.NoteBlock
import com.gru.app.core.model.NotePage
import com.gru.app.core.model.Notebook

/** A new notebook with its first page. */
suspend fun NotebookStore.create(
    name: String,
    folderId: String?,
    newId: () -> String,
): Notebook {
    val notebook = Notebook(newId(), name, folderId)
    save(notebook)
    save(NotePage(newId(), notebook.id, 0))
    return notebook
}

/** Puts [blocks] after what the page already holds. */
suspend fun NoteBlockStore.append(
    pageId: String,
    blocks: List<NoteBlock>,
) {
    val next = (of(pageId).lastOrNull()?.position ?: -1) + 1
    save(blocks.mapIndexed { i, block -> block.copy(pageId = pageId, position = next + i) })
}
