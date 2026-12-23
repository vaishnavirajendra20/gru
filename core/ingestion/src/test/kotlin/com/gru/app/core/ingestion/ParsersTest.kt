package com.gru.app.core.ingestion

import com.gru.app.core.common.AppResult
import com.gru.app.core.model.AppError
import com.gru.app.core.model.DocumentType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ParsersTest {
    @get:Rule val folder = TemporaryFolder()

    private fun read(
        parser: DocumentParser,
        file: File,
        fromPage: Int = 1,
    ): Pair<AppError?, List<String>> {
        val pages = mutableListOf<String>()
        val error = runBlocking { runCatching { parser.parse(listOf(file), fromPage) { _, _, page -> pages += page.text } } }
        return error.getOrElse { (it as Unreadable).error } to pages
    }

    private fun zip(vararg parts: Pair<String, String>): File =
        folder.newFile().also { file ->
            ZipOutputStream(file.outputStream()).use { out ->
                parts.forEach { (name, text) ->
                    out.putNextEntry(ZipEntry(name))
                    out.write(text.toByteArray())
                    out.closeEntry()
                }
            }
        }

    @Test
    fun typesComeFromTheBytesAndOnlyThenFromTheName() {
        fun type(
            head: String,
            name: String,
        ) = TypeDetector.detect(head.toByteArray(Charsets.ISO_8859_1), name)

        assertEquals(AppResult.Ok(DocumentType.PDF), type("%PDF-1.7", "x.txt"))
        assertEquals(AppResult.Ok(DocumentType.IMAGE), type("\u00FF\u00D8\u00FF\u00E0", "x"))
        assertEquals(AppResult.Ok(DocumentType.IMAGE), type("\u0089PNG\r\n", "x"))
        assertEquals(AppResult.Ok(DocumentType.IMAGE), type("RIFF0000WEBP", "x"))
        assertEquals(AppResult.Ok(DocumentType.DOCX), type("PK\u0003\u0004", "a.DOCX"))
        assertEquals(AppResult.Ok(DocumentType.SLIDES), type("PK\u0003\u0004", "a.pptx"))
        assertEquals(AppResult.Ok(DocumentType.MARKDOWN), type("# Title", "a.md"))
        assertEquals(AppResult.Err(AppError.FileProtected), type("\u00D0\u00CF\u0011\u00E0", "a.docx"))
        assertEquals(AppResult.Err(AppError.UnsupportedFormat), type("PK\u0003\u0004", "a.zip"))
        assertEquals(AppResult.Err(AppError.UnsupportedFormat), type("MZ", "a.exe"))
    }

    @Test
    fun longTextIsCutIntoPagesWithoutLosingAnyOfIt() {
        val text = (1..300).joinToString("\n") { "Line number $it about cells." }
        val pages = Paginator.pages(text)
        assertTrue(pages.size > 3)
        assertEquals(text, pages.joinToString("\n"))
        assertEquals(1, Paginator.pages("x".repeat(2000)).size)
        assertEquals("y".repeat(9000), Paginator.pages("y".repeat(9000)).joinToString(""))
    }

    @Test
    fun emptyAndBinaryTextFilesAreRefused() {
        val parser = TextParser()
        assertEquals(AppError.ParseFailed, read(parser, folder.newFile().apply { writeText("  \n") }).first)
        assertEquals(AppError.ParseFailed, read(parser, folder.newFile().apply { writeText("a\u0000b") }).first)
    }

    @Test
    fun aWordDocumentKeepsHeadingsAndPageBreaks() {
        val xml =
            """<w:document xmlns:w="w"><w:body>
            <w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>Cells</w:t></w:r></w:p>
            <w:p><w:r><w:t>A cell is </w:t></w:r><w:r><w:t>small.</w:t><w:br w:type="page"/></w:r></w:p>
            <w:p><w:r><w:t>Page two.</w:t></w:r></w:p></w:body></w:document>"""
        val (error, pages) = read(DocxParser(), zip("word/document.xml" to xml))
        assertNull(error)
        assertEquals(listOf("# Cells\nA cell is small.", "Page two."), pages)
    }

    @Test
    fun slidesComeInTheOrderOfThePresentation() {
        fun slide(text: String) = """<p:sld xmlns:p="p" xmlns:a="a"><a:p><a:r><a:t>$text</a:t></a:r></a:p></p:sld>"""
        val file =
            zip(
                "ppt/presentation.xml" to
                    """<p:presentation xmlns:p="p" xmlns:r="r"><p:sldIdLst>
                    <p:sldId r:id="b"/><p:sldId r:id="a"/></p:sldIdLst></p:presentation>""",
                "ppt/_rels/presentation.xml.rels" to
                    """<Relationships><Relationship Id="a" Target="slides/slide1.xml"/>
                    <Relationship Id="b" Target="slides/slide2.xml"/></Relationships>""",
                "ppt/slides/slide1.xml" to slide("Second"),
                "ppt/slides/slide2.xml" to slide("First"),
            )
        assertEquals(listOf("First", "Second"), read(SlidesParser(), file).second)
        assertEquals(listOf("Second"), read(SlidesParser(), file, fromPage = 2).second)
    }

    @Test
    fun documentTypeDeclarationsAreNotRead() {
        val xml = """<!DOCTYPE x [<!ENTITY a "b">]><w:document xmlns:w="w"/>"""
        assertEquals(AppError.ParseFailed, read(DocxParser(), zip("word/document.xml" to xml)).first)
    }

    @Test
    fun thePageIsFoundInAPhoto() {
        val width = 100
        val height = 80
        // A bright sheet from (20, 10) to (79, 69) on a dark table.
        val light = IntArray(width * height) { if (it % width in 20..79 && it / width in 10..69) 220 else 30 }
        val quad = PageDetector.detect(light, width, height)
        assertEquals(20f / 99, quad.topLeft.x, 0.01f)
        assertEquals(10f / 79, quad.topLeft.y, 0.01f)
        assertEquals(79f / 99, quad.bottomRight.x, 0.01f)
        assertEquals(69f / 79, quad.bottomRight.y, 0.01f)
        assertEquals(Quad.FULL, PageDetector.detect(IntArray(width * height) { 30 }, width, height))
        assertEquals(59 to 59, quad.size(width, height))
    }
}
