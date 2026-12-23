package com.gru.app.core.ingestion

import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.model.AppError
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PdfBoxTextExtractorTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val extractor = PdfBoxTextExtractor(context)

    private fun pdf(
        name: String,
        vararg pages: String,
        password: String? = null,
    ): File {
        val file = File(context.cacheDir, name)
        PDDocument().use { document ->
            pages.forEach { text ->
                val page = PDPage()
                document.addPage(page)
                PDPageContentStream(document, page).use {
                    it.beginText()
                    it.setFont(PDType1Font.HELVETICA, 12f)
                    it.newLineAtOffset(72f, 700f)
                    it.showText(text)
                    it.endText()
                }
            }
            password?.let { document.protect(StandardProtectionPolicy(it, it, AccessPermission())) }
            document.save(file)
        }
        return file
    }

    private fun read(file: File): Pair<AppError?, List<String>> {
        val pages = mutableListOf<String>()
        val error = runBlocking { extractor.extract(file, 1) { _, _, page -> pages += page.text } }
        return error to pages
    }

    @Test
    fun readsEachPageInOrder() {
        val (error, pages) = read(pdf("two.pdf", "Osmosis moves water.", "Force equals mass times acceleration."))
        assertNull(error)
        assertEquals(listOf("Osmosis moves water.", "Force equals mass times acceleration."), pages)
    }

    @Test
    fun picturesAndThePlaceOfTextAreReported() {
        val file = File(context.cacheDir, "picture.pdf")
        PDDocument().use { document ->
            val page = PDPage()
            document.addPage(page)
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            PDPageContentStream(document, page).use {
                it.drawImage(LosslessFactory.createFromImage(document, bitmap), 0f, 0f, page.mediaBox.width, page.mediaBox.height / 2)
                it.beginText()
                it.setFont(PDType1Font.HELVETICA, 12f)
                it.newLineAtOffset(72f, 700f)
                it.showText("Near the top")
                it.endText()
            }
            document.save(file)
        }
        val pages = mutableListOf<ParsedPage>()
        assertNull(runBlocking { extractor.extract(file, 1) { _, _, page -> pages += page } })
        assertEquals(0.5f, pages.single().pictures, 0.01f)
        val line = pages.single().lines.single()
        assertEquals("Near the top", line.text)
        assertTrue(line.top < 0.15f && line.left in 0.1f..0.13f)
    }

    @Test
    fun damagedAndProtectedFilesAreTypedErrors() {
        val damaged = File(context.cacheDir, "bad.pdf").apply { writeText("%PDF-1.7 this is not really a pdf") }
        assertEquals(AppError.ParseFailed, read(damaged).first)
        assertEquals(AppError.FileProtected, read(pdf("locked.pdf", "secret", password = "pw")).first)
    }
}
