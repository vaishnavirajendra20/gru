package com.gru.app.core.ingestion

import com.gru.app.core.aiapi.Box
import com.gru.app.core.aiapi.ImageRef
import com.gru.app.core.aiapi.OcrProvider
import com.gru.app.core.aiapi.TextBlock
import com.gru.app.core.common.AppResult
import com.gru.app.core.common.ContentFreeLogger
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.model.AnnotationType
import com.gru.app.core.model.AppError
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.DocumentType
import com.gru.app.core.model.HighlightColour
import com.gru.app.core.model.ImportStage
import com.gru.app.core.model.PageAnnotation
import com.gru.app.core.model.PageBox
import com.gru.app.core.model.UntrustedText
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import com.gru.app.core.storage.names
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.InputStream

/** Stands for the process being killed: nothing may catch it. */
private class Killed : Error()

class ImportPipelineTest {
    @get:Rule val folder = TemporaryFolder()

    private val store = MemoryStore()
    private val contents = mutableMapOf<String, String>()
    private val released = mutableListOf<String>()
    private val enqueued = mutableListOf<String>()
    private val notices = mutableListOf<ImportNotice>()
    private var failure: AppError? = null
    private var revoked = false
    private var ids = 0

    private val sources =
        object : ImportSources {
            override fun open(source: String): InputStream? {
                if (revoked) throw SecurityException("permission revoked")
                return contents[source]?.toByteArray(Charsets.ISO_8859_1)?.inputStream()
            }

            override fun release(source: String) {
                released += source
            }
        }

    /** Two pages, the second saying what the file says, so that versions differ. */
    private val extractor =
        PdfTextExtractor { file, fromPage, onPage ->
            if (fromPage <= 1) onPage(1, 2, ParsedPage("Cells are small."))
            failure ?: run {
                onPage(2, 2, ParsedPage(file.readText().removePrefix("%PDF-")))
                null
            }
        }

    private val inline =
        object : DispatcherProvider {
            override val main = Dispatchers.Unconfined
            override val default = Dispatchers.Unconfined
            override val io = Dispatchers.Unconfined
        }

    /** What recognising any page gives; null means the reading models are not installed. */
    private var recognised: String? = null

    private val reader =
        PageReader(
            object : PageImages {
                override fun page(
                    documentId: String,
                    type: DocumentType,
                    originals: List<File>,
                    number: Int,
                ) = ImageRef("page-$number", 100, 100)

                override fun discard(image: ImageRef) = Unit
            },
            object : OcrProvider {
                override suspend fun recognize(
                    image: ImageRef,
                    languages: Set<String>,
                ): AppResult<List<TextBlock>> {
                    val text = recognised ?: return AppResult.Err(AppError.ModelMissing)
                    return AppResult.Ok(listOf(TextBlock(UntrustedText(text), Box(0f, 0f, 90f, 10f), 0.95f)))
                }
            },
        )

    private val files by lazy { FileStore(folder.root, reserveBytes = 10).also { it.ensureLayout() } }
    private val services = ImportServices(inline, { 1L }, { "d${++ids}" }, ContentFreeLogger {})

    private val marks = MemoryAnnotations()

    /** The stored page text laid out on one line, standing for what would be read from the reader PDF. */
    private fun printed(
        document: Document,
        page: Int,
    ) = printedChars(runBlocking { store.pages(document.id, document.version) }.first { it.number == page }.text)

    private fun pipeline(entering: (ImportStage) -> Unit = {}) =
        ImportPipeline(
            store,
            store,
            files,
            sources,
            listOf(PdfParser(extractor), ImageParser(), TextParser()),
            { _, _, pages, out -> out.write(pages.joinToString("|").toByteArray()) },
            reader,
            Structures(store, files) { PdfLayout() },
            Chunker(),
            services,
            Reanchoring(store, marks, files) { _, page -> printed(store.saved.values.single(), page) }::run,
        ).also { it.hooks = PipelineHooks(notice = { notice -> notices += notice }, entering = entering) }

    private val scheduler =
        object : ImportScheduler {
            override fun enqueue(documentId: String) {
                enqueued += documentId
            }

            override fun cancel(documentId: String) = Unit
        }

    private fun importer(pipeline: ImportPipeline = pipeline()) =
        DocumentImporter(store, store, pipeline, scheduler, CoroutineScope(Dispatchers.Unconfined), services)

    private fun add(
        name: String,
        vararg texts: String,
    ): String {
        val uris = texts.map { text -> "content://${contents.size}".also { contents[it] = text } }
        runBlocking { importer().import(listOf(ImportRequest(name, uris))).join() }
        return enqueued.last()
    }

    private fun run(
        id: String,
        pipeline: ImportPipeline = pipeline(),
    ) = runBlocking { pipeline.run(id) }

    private fun pages(id: String) = runBlocking { store.pages(id).map { it.text } }

    private val job get() = runBlocking { store.jobs().singleOrNull() }

    private fun file(path: String) = File(folder.root, "documents/$path")

    @Test
    fun foldersOfDocumentsThatAreGoneAreRemoved() =
        runBlocking {
            MemoryStore().let { store ->
                store.insert(Document("kept", "Cells", "hash", 1, 1))
                listOf("kept", "gone").forEach { files.write(StorageArea.DOCUMENTS, "$it/original.txt", "x".byteInputStream()) }
                sweepOrphans(files, store)
                assertEquals(listOf("kept"), files.names(StorageArea.DOCUMENTS))
            }
        }

    @Test
    fun scannedPagesStillWaitingSurviveTheStartupSweep() =
        runBlocking {
            files.write(StorageArea.DOCUMENTS, "incoming/page.jpg", "x".byteInputStream())
            sweepOrphans(files, MemoryStore())
            assertEquals("x", file("incoming/page.jpg").readText())
        }

    @Test
    fun keepsTheOriginalItsPagesAndAVersion() {
        val id = add("Notes.pdf", "%PDF-Plants make glucose.")
        run(id)
        val document = store.saved.getValue(id)
        assertEquals(DocumentState.READY, document.state)
        assertEquals("Notes", document.title)
        assertEquals(2 to 2, document.pageCount to document.textPages)
        assertEquals("%PDF-Plants make glucose.", file("$id/original.pdf").readText())
        assertEquals(listOf("Cells are small.", "Plants make glucose."), pages(id))
        assertEquals(listOf(1, 2), store.chunks.getValue(id).map { it.page })
        assertEquals(PARSER_VERSION, runBlocking { store.versions(id).single().parserVersion })
        assertNull(job)
        assertEquals(listOf("content://0"), released)
    }

    @Test
    fun resumesAfterBeingKilledBeforeAnyStep() {
        ImportStage.entries.forEach { stage ->
            val id = add("$stage.pdf", "%PDF-$stage")
            val killed = runCatching { run(id, pipeline { if (it == stage) throw Killed() }) }
            assertEquals("killed at $stage", true, killed.exceptionOrNull() is Killed)
            assertEquals(stage, job?.stage)
            run(id)
            assertEquals("after $stage", DocumentState.READY, store.saved.getValue(id).state)
            assertEquals(listOf("Cells are small.", "$stage"), pages(id))
            assertNull(job)
        }
    }

    @Test
    fun aStepThatKillsTheProcessEveryTimeEndsAsAFailure() {
        val id = add("Notes.pdf", "%PDF-x")
        repeat(3) { runCatching { run(id, pipeline { if (it == ImportStage.PARSE) throw Killed() }) } }
        run(id)
        assertEquals(DocumentState.FAILED, store.saved.getValue(id).state)
    }

    @Test
    fun filesChunkedAnOlderWayAreCutAgainWhenTheLibraryOpens() {
        val id = add("Notes.pdf", "%PDF-Plants make glucose.")
        run(id)
        val made = runBlocking { store.versions(id).single() }
        runBlocking {
            store.addVersion(made.copy(chunkerVersion = "2"))
            store.replaceChunks(id, emptyList())
            importer().refresh().join()
        }
        assertEquals(listOf(CHUNKER_VERSION, CHUNKER_VERSION), store.chunks.getValue(id).map { it.chunkerVersion })
        assertEquals(made, runBlocking { store.versions(id).single() })
    }

    @Test
    fun aFileIsNotReadyUntilItsSearchIndexIsSound() {
        val id = add("Notes.pdf", "%PDF-Plants make glucose.")
        val broken = pipeline()
        broken.hooks = PipelineHooks(validate = { false })
        run(id, broken)
        assertEquals(DocumentState.FAILED, store.saved.getValue(id).state)
    }

    @Test
    fun theSameFileIsNotImportedTwice() {
        run(add("Notes.pdf", "%PDF-same"))
        run(add("Copy.pdf", "%PDF-same"))
        assertEquals(listOf("d1"), store.saved.keys.toList())
        assertEquals(listOf<ImportNotice>(ImportNotice.Duplicate), notices)
        assertEquals(listOf("d1"), file("").list().orEmpty().toList())
    }

    @Test
    fun aDamagedFileKeepsNoPagesAndCanBeRetriedWithoutItsSource() {
        val id = add("Notes.pdf", "%PDF-broken")
        failure = AppError.ParseFailed
        run(id)
        assertEquals(DocumentState.FAILED, store.saved.getValue(id).state)
        assertEquals(AppError.ParseFailed, job?.error)
        assertEquals(emptyList<String>(), pages(id))

        failure = null
        revoked = true
        runBlocking { importer().retry(id).join() }
        run(id)
        assertEquals(DocumentState.READY, store.saved.getValue(id).state)
    }

    @Test
    fun aRevokedPermissionFailsTheImportAndSaysSo() {
        val id = add("Notes.pdf", "%PDF-x")
        revoked = true
        run(id)
        assertEquals(AppError.FileUnreadable, job?.error)
        assertEquals(DocumentState.FAILED, store.saved.getValue(id).state)
    }

    @Test
    fun whatCannotBeReadIsRefused() {
        val zip = add("Archive.zip", "PK archive")
        run(zip)
        assertEquals(AppError.UnsupportedFormat, store.saved.getValue(zip).error)
        runBlocking { importer().remove(zip).join() }
        assertEquals(emptyList<String>(), file("").list().orEmpty().toList())
    }

    @Test
    fun aNewerFileReplacesTheOldVersionOnlyWhenItSucceeds() {
        val id = add("Notes.pdf", "%PDF-first")
        run(id)
        contents["content://new"] = "%PDF-second"
        val newer = ImportRequest("Notes.pdf", listOf("content://new"))

        failure = AppError.ParseFailed
        runBlocking { importer().replace(id, newer).join() }
        run(id)
        assertEquals(DocumentState.READY, store.saved.getValue(id).state)
        assertEquals(listOf("Cells are small.", "first"), pages(id))
        assertEquals(listOf("Cells are small.", "first"), store.chunks.getValue(id).map { it.text })
        assertEquals(AppError.ParseFailed, job?.error)

        failure = null
        runBlocking { importer().retry(id).join() }
        run(id)
        assertEquals(2, store.saved.getValue(id).version)
        assertEquals(listOf("Cells are small.", "second"), pages(id))
        assertEquals("%PDF-second", file("$id/original-v2.pdf").readText())
        assertEquals(false, file("$id/original.pdf").exists())
        assertEquals(2, runBlocking { store.versions(id).size })
    }

    @Test
    fun highlightsFollowTheirWordsIntoANewVersionAndAreKeptWhenTheyAreGone() {
        val id = add("Notes.pdf", "%PDF-Plants make glucose in daylight.")
        run(id)
        val kept = mark(id, "kept", 2, "glucose", before = "plantsmake", after = "indaylight.")
        val gone = mark(id, "gone", 2, "daylight", before = "glucosein", after = ".")
        val elsewhere = mark(id, "moved", 1, "small", before = "cellsare", after = ".")
        listOf(kept, gone, elsewhere).forEach { runBlocking { marks.save(it) } }
        contents["content://new"] = "%PDF-In the sun, plants make glucose indoors."
        runBlocking { importer().replace(id, ImportRequest("Notes.pdf", listOf("content://new"))).join() }
        run(id)

        val after = runBlocking { marks.of(id) }.associateBy { it.id }
        assertEquals(2 to 2, after.getValue("kept").let { it.version to it.page })
        assertEquals("insun,plantsmake".takeLast(10), after.getValue("kept").before.takeLast(10))
        assertEquals(2, after.getValue("moved").version)
        // The words are not in the new file, so it stays as it was, to be shown as not found.
        assertEquals(gone, after.getValue("gone"))
    }

    private fun mark(
        document: String,
        id: String,
        page: Int,
        words: String,
        before: String,
        after: String,
    ) = PageAnnotation(
        id,
        document,
        1,
        page,
        AnnotationType.HIGHLIGHT,
        HighlightColour.YELLOW,
        listOf(PageBox(0.1f, 0.1f, 0.2f, 0.12f)),
        words,
        before,
        after,
    )

    @Test
    fun replacingWithTheSameFileChangesNothing() {
        val id = add("Notes.pdf", "%PDF-first")
        run(id)
        runBlocking { importer().replace(id, ImportRequest("Notes.pdf", listOf("content://0"))).join() }
        run(id)
        assertEquals(1, store.saved.getValue(id).version)
        assertEquals(ImportNotice.Unchanged, notices.single())
        assertNull(job)
        assertEquals(true, file("$id/original.pdf").exists())
    }

    @Test
    fun cancellingKeepsANewFileForLaterAndDropsAReplacement() {
        val id = add("Notes.pdf", "%PDF-first")
        runBlocking { importer().cancel(id).join() }
        assertEquals(AppError.Cancelled, job?.error)
        assertEquals(DocumentState.FAILED, store.saved.getValue(id).state)
        runBlocking { importer().retry(id).join() }
        run(id)

        contents["content://new"] = "%PDF-second"
        runBlocking {
            importer().replace(id, ImportRequest("Notes.pdf", listOf("content://new"))).join()
            importer().cancel(id).join()
        }
        assertNull(job)
        assertEquals(DocumentState.READY, store.saved.getValue(id).state)
    }

    @Test
    fun picturesAndTextGetAReaderPdfPageForPage() {
        val scan = add("Scanned pages.jpg", "\u00FF\u00D8\u00FF one", "\u00FF\u00D8\u00FF two")
        val text = add("Week 1.md", "# Cells\nA cell is small.")
        run(text)
        assertEquals(1, store.saved.getValue(text).pageCount)
        assertEquals("# Cells\nA cell is small.", file("$text/reader.pdf").readText())
        assertEquals(
            "Cells",
            store.chunks
                .getValue(text)
                .single()
                .heading,
        )
        run(scan)
        assertEquals(2 to 0, store.saved.getValue(scan).let { it.pageCount to it.textPages })
        assertEquals("\u00FF\u00D8\u00FF two", file("$scan/original/2.img").readText(Charsets.ISO_8859_1))
        assertEquals(true, file("$scan/reader.pdf").exists())
    }

    @Test
    fun aScanIsReadAgainOnceTheReadersAreInstalled() {
        val scan = add("Scan.jpg", "\u00FF\u00D8\u00FF page")
        run(scan)
        assertEquals(0 to 1, store.saved.getValue(scan).let { it.textPages to it.doubtfulPages })

        recognised = "Water boils at a lower temperature on a mountain."
        runBlocking { importer().reread(scan).join() }
        assertEquals(scan, enqueued.last())
        run(scan)
        val document = store.saved.getValue(scan)
        assertEquals(listOf(2, 1, 0), listOf(document.version, document.textPages, document.doubtfulPages))
        assertEquals(listOf(recognised), pages(scan))
        assertEquals(
            recognised,
            store.chunks
                .getValue(scan)
                .single()
                .text,
        )
        assertEquals(true, file("$scan/original-v2/1.img").exists())
        assertEquals(false, file("$scan/original/1.img").exists())
    }

    @Test
    fun refreshRunsUnfinishedImportsAgainButNotFailedOnes() {
        val waiting = add("A.pdf", "%PDF-a")
        val failed = add("B.pdf", "%PDF-b")
        runBlocking { importer().cancel(failed).join() }
        enqueued.clear()
        runBlocking { importer().refresh().join() }
        assertEquals(listOf(waiting), enqueued)
    }
}
