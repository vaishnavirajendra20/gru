package com.gru.app.core.ingestion

import com.gru.app.core.database.AnnotationStore
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.LibraryFeed
import com.gru.app.core.database.LibraryStore
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentType
import com.gru.app.core.model.Filing
import com.gru.app.core.model.Folder
import com.gru.app.core.model.lineage
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val NAME_CHARS = 60
private val UNSAFE = Regex("""[^\p{L}\p{N} ._()-]+""")

/**
 * Copies documents out as one zip (plan T4.2.4): for each, the original file or pictures, the text read from it,
 * what was worked out about it, and how it was filed. Nothing in the app is changed. Calls block.
 */
class LibraryExport(
    private val files: FileStore,
    private val store: DocumentStore,
    private val library: LibraryStore,
    private val feed: LibraryFeed,
    private val annotations: AnnotationStore,
) {
    /** A null [ids] means every document. Returns how many were written; [out] is closed. */
    suspend fun write(
        ids: Set<String>?,
        out: OutputStream,
    ): Int {
        val chosen = store.documents().filter { ids == null || it.id in ids }
        val folders = library.folders().first()
        val filings = library.filings().first()
        val used = mutableSetOf<String>()
        ZipOutputStream(out).use { zip ->
            chosen.forEach { document ->
                val base =
                    document.title
                        .replace(UNSAFE, "_")
                        .trim(' ', '.')
                        .take(NAME_CHARS)
                        .ifEmpty { "file" }
                val name = generateSequence(1) { it + 1 }.map { if (it == 1) base else "$base ($it)" }.first { used.add(it.lowercase()) }
                write(zip, name, document, filings[document.id] ?: Filing(document.id), folders)
            }
        }
        return chosen.size
    }

    private suspend fun write(
        zip: ZipOutputStream,
        folder: String,
        document: Document,
        filing: Filing,
        folders: List<Folder>,
    ) {
        val originals = DocumentFiles.originals(files, document.id, document.version, document.type)
        originals.forEachIndexed { i, file ->
            val name = if (document.type == DocumentType.IMAGE) "page-${i + 1}${picture(file)}" else "original.${file.extension}"
            zip.entry("$folder/$name") { file.inputStream().use { it.copyTo(zip) } }
        }
        val text = store.pages(document.id).joinToString("\n\n") { "--- Page ${it.number} ---\n${it.text}" }
        zip.entry("$folder/text.txt") { zip.write(text.toByteArray()) }
        val structure = files.resolve(StorageArea.DOCUMENTS, DocumentFiles.structure(document.id, document.version))
        if (structure.isFile) zip.entry("$folder/structure.json") { structure.inputStream().use { it.copyTo(zip) } }
        val marked = feed.bookmarks(document.id).first()
        val noted = annotations.of(document.id)
        val details =
            buildJsonObject {
                put("title", document.title)
                put("type", document.type.name)
                put("pages", document.pageCount)
                put("folder", folders.lineage(filing.folderId).reversed().joinToString("/") { it.name })
                put("subject", filing.subject)
                put("archived", filing.archived)
                putJsonArray("tags") { filing.tags.forEach { add(JsonPrimitive(it)) } }
                putJsonArray("bookmarks") { marked.forEach { add(JsonPrimitive(it.page)) } }
                putJsonArray("annotations") {
                    noted.forEach {
                        addJsonObject {
                            put("page", it.page)
                            put("type", it.type.name)
                            put("colour", it.colour.name)
                            put("words", it.text)
                            put("note", it.note)
                            // Marked on an earlier version of the file and not found in this one.
                            put("notFound", it.version < document.version)
                        }
                    }
                }
            }
        zip.entry("$folder/details.json") { zip.write(details.toString().toByteArray()) }
    }

    /** The stored pictures have no extension of their own. */
    private fun picture(file: File): String {
        val first = file.inputStream().use { it.read() }
        return when (first) {
            PNG_FIRST -> ".png"
            WEBP_FIRST -> ".webp"
            else -> ".jpg"
        }
    }

    private fun ZipOutputStream.entry(
        name: String,
        content: () -> Unit,
    ) {
        putNextEntry(ZipEntry(name))
        content()
        closeEntry()
    }

    private companion object {
        const val PNG_FIRST = 0x89
        const val WEBP_FIRST = 'R'.code
    }
}
