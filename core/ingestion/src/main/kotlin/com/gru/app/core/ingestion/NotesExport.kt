package com.gru.app.core.ingestion

import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.NoteBlockStore
import com.gru.app.core.database.NotebookStore
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.Folder
import com.gru.app.core.model.NoteBlock
import com.gru.app.core.model.Notebook
import com.gru.app.core.model.lineage
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val NAME_CHARS = 60
private val UNSAFE = Regex("""[^\p{L}\p{N} ._()-]+""")

/** [title] as a folder name in a zip that no earlier entry of [used] has. */
internal fun entryName(
    title: String,
    otherwise: String,
    used: MutableSet<String>,
): String {
    val base =
        title
            .replace(UNSAFE, "_")
            .trim(' ', '.')
            .take(NAME_CHARS)
            .ifEmpty { otherwise }
    return generateSequence(1) { it + 1 }.map { if (it == 1) base else "$base ($it)" }.first { used.add(it.lowercase()) }
}

/** Where a block's file is in the zip: drawings are stroke files, not pictures. */
private fun held(block: NoteBlock) = if (block.kind == BlockKind.INK) "drawings/${block.id}" else "pictures/${block.id}"

/** The student's notebooks in the export of everything (plan T4.2.4): a folder each, with its pages and pictures. */
class NotesExport(
    private val files: FileStore,
    private val notebooks: NotebookStore,
    private val blocks: NoteBlockStore,
    private val documents: DocumentStore,
) {
    internal suspend fun write(
        zip: ZipOutputStream,
        folders: List<Folder>,
    ) {
        val titles = documents.documents().associate { it.id to it.title }
        val used = mutableSetOf<String>()
        notebooks.notebooks().first().forEach { write(zip, "notebooks/${entryName(it.name, "notebook", used)}", it, titles, folders) }
    }

    private suspend fun write(
        zip: ZipOutputStream,
        folder: String,
        notebook: Notebook,
        titles: Map<String, String>,
        folders: List<Folder>,
    ) {
        val pages = notebooks.pages(notebook.id).first().map { it to blocks.of(it.id) }
        pages.flatMap { it.second }.forEach { block ->
            val picture = block.image?.let { files.resolve(StorageArea.NOTEBOOKS, it) }
            if (picture?.isFile == true) {
                zip.putNextEntry(ZipEntry("$folder/${held(block)}"))
                picture.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        val json =
            buildJsonObject {
                put("name", notebook.name)
                put("folder", folders.lineage(notebook.folderId).reversed().joinToString("/") { it.name })
                putJsonArray("pages") {
                    pages.forEach { (page, held) ->
                        addJsonObject {
                            put("title", page.title)
                            put("template", page.template.name)
                            putJsonArray("blocks") {
                                held.forEach { block ->
                                    addJsonObject {
                                        put("kind", block.kind.name)
                                        put("text", block.text)
                                        block.image?.let { put(if (block.kind == BlockKind.INK) "drawing" else "picture", held(block)) }
                                        block.link?.let { link ->
                                            put("sourceFile", titles[link.documentId] ?: "removed")
                                            put("sourcePage", link.page)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        zip.putNextEntry(ZipEntry("$folder/notebook.json"))
        zip.write(json.toString().toByteArray())
        zip.closeEntry()
    }
}
