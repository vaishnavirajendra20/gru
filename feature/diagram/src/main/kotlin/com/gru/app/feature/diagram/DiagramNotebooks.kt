package com.gru.app.feature.diagram

import com.gru.app.core.common.AppResult
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.NoteBlockStore
import com.gru.app.core.database.NotebookStore
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.NoteBlock
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Adds a diagram's picture to a notebook as a picture block. */
class DiagramNotebooks
    @Inject
    constructor(
        private val store: NotebookStore,
        private val blocks: NoteBlockStore,
        private val files: FileStore,
        private val ids: IdGenerator,
    ) {
        fun all() = store.notebooks()

        suspend fun put(
            notebookId: String,
            picture: ByteArray,
        ): Boolean {
            val page = store.pages(notebookId).first().lastOrNull() ?: return false
            val id = ids.newId()
            val name = "$notebookId/$id"
            val written = files.write(StorageArea.NOTEBOOKS, name, picture.inputStream()) is AppResult.Ok
            if (written) {
                val after = (blocks.of(page.id).maxOfOrNull { it.position } ?: -1) + 1
                blocks.save(listOf(NoteBlock(id, page.id, after, BlockKind.IMAGE, image = name)))
            }
            return written
        }
    }
