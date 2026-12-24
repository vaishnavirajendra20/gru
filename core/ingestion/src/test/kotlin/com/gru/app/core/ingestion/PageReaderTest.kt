package com.gru.app.core.ingestion

import com.gru.app.core.aiapi.ImageRef
import com.gru.app.core.aiapi.OcrProvider
import com.gru.app.core.aiapi.TextBlock
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.AppError
import com.gru.app.core.model.BlockType
import com.gru.app.core.model.DocumentType
import com.gru.app.core.model.PageSource
import com.gru.app.core.model.UntrustedText
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class PageReaderTest {
    private var recognised: AppResult<List<TextBlock>> = AppResult.Ok(emptyList())
    private var rendered = 0
    private var drawable = true

    private val reader =
        PageReader(
            object : PageImages {
                override fun page(
                    documentId: String,
                    type: DocumentType,
                    originals: List<File>,
                    number: Int,
                ): ImageRef? {
                    rendered++
                    return ImageRef("p", 100, 100).takeIf { drawable }
                }

                override fun discard(image: ImageRef) = Unit
            },
            object : OcrProvider {
                override suspend fun recognize(
                    image: ImageRef,
                    languages: Set<String>,
                ) = recognised
            },
        )

    private fun read(
        parsed: ParsedPage,
        type: DocumentType = DocumentType.PDF,
    ) = runBlocking { reader.read("d", type, emptyList(), 1, parsed).page }

    private fun says(
        text: String,
        confidence: Float,
    ) {
        recognised = AppResult.Ok(listOf(TextBlock(UntrustedText(text), null, confidence)))
    }

    @Test
    fun aScanKeepsItsLinesSoThatTheyCanBeSelected() {
        says("Recognised words from the scan.", 0.95f)
        val found = runBlocking { reader.read("d", DocumentType.PDF, emptyList(), 1, ParsedPage("", pictures = 1f)) }
        assertEquals(listOf("Recognised words from the scan."), found.blocks.filter { it.type == BlockType.LINE }.map { it.text })
    }

    private val typed = "A page that already carries enough of its own text."

    @Test
    fun aPageWithItsOwnTextIsNotRecognised() {
        val page = read(ParsedPage(typed, pictures = 0.9f))
        assertEquals(PageSource.EMBEDDED, page.source)
        assertEquals(0, rendered)
        read(ParsedPage("Figure 2"))
        read(ParsedPage("# x"), DocumentType.MARKDOWN)
        assertEquals(0, rendered)
    }

    @Test
    fun aScanIsRecognisedAndAnUnsureOneIsFlagged() {
        says("Recognised words from the scan.", 0.95f)
        val sure = read(ParsedPage("", pictures = 1f))
        assertEquals(PageSource.OCR to false, sure.source to sure.doubtful)
        says("Rec0gn1sed w0rds", 0.6f)
        val unsure = read(ParsedPage("12", pictures = 1f))
        assertEquals("Rec0gn1sed w0rds" to true, unsure.text to unsure.doubtful)
    }

    @Test
    fun aPictureThatCannotBeReadSaysSoAndABlankPageDoesNot() {
        recognised = AppResult.Err(AppError.ModelMissing)
        assertEquals(PageSource.NONE, read(ParsedPage("", pictures = 1f)).source)
        assertEquals(PageSource.NONE, read(ParsedPage("", pictures = 1f), DocumentType.IMAGE).source)
        assertEquals(PageSource.EMBEDDED, read(ParsedPage("")).source)
        drawable = false
        assertEquals(PageSource.NONE, read(ParsedPage("", pictures = 1f)).source)
    }
}
