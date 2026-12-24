package com.gru.app.feature.notebook

import android.content.Context
import android.net.Uri
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.NoteBlockStore
import com.gru.app.core.database.NotebookStore
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.Notebook
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/** Writes a notebook to a file the student picked. */
class NotebookExports
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val notebooks: NotebookStore,
        private val blocks: NoteBlockStore,
        private val documents: DocumentStore,
        private val files: FileStore,
        private val autosave: Autosave,
        private val ink: InkStore,
    ) {
        /** False if the file could not be written. */
        suspend fun write(
            notebook: Notebook,
            to: Uri,
            pdf: Boolean,
        ): Boolean =
            withContext(Dispatchers.IO) {
                autosave.flush()
                ink.flush()
                val titles = documents.documents().associate { it.id to it.title }
                val pages =
                    notebooks.pages(notebook.id).first().map { page ->
                        val held = blocks.of(page.id)
                        val sources =
                            held
                                .mapNotNull { block -> block.link?.let { block.id to context.resources.sourceLabel(it, titles) } }
                                .toMap()
                        ExportPage(page, held, sources)
                    }
                val export = NotebookExport { files.resolve(StorageArea.NOTEBOOKS, it) }
                try {
                    val out = context.contentResolver.openOutputStream(to, "wt") ?: return@withContext false
                    out.use {
                        if (pdf) {
                            val labels =
                                mapOf(
                                    BlockKind.AI to context.getString(R.string.note_ai),
                                    BlockKind.EXCERPT to context.getString(R.string.note_excerpt),
                                )
                            export.pdf(pages, labels, it)
                        } else {
                            export.data(notebook, pages, it)
                        }
                    }
                    true
                } catch (ignored: IOException) {
                    false
                } catch (ignored: SecurityException) {
                    false
                }
            }
    }
