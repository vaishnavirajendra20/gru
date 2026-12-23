package com.gru.app.core.ingestion

import android.content.Context
import android.graphics.Path
import android.graphics.PointF
import com.gru.app.core.model.AppError
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.contentstream.PDFGraphicsStreamEngine
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImage
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.IOException
import kotlin.math.abs

private const val MAIN_MEMORY_BYTES = 32L * 1024 * 1024

class PdfBoxTextExtractor(
    context: Context,
) : PdfTextExtractor {
    init {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

    @Suppress("TooGenericExceptionCaught") // a damaged file makes the parser throw all kinds of runtime errors
    override suspend fun extract(
        file: File,
        fromPage: Int,
        onPage: suspend (number: Int, total: Int, page: ParsedPage) -> Unit,
    ): AppError? =
        try {
            PDDocument.load(file, MemoryUsageSetting.setupMixed(MAIN_MEMORY_BYTES)).use { read(it, fromPage, onPage) }
        } catch (ignored: InvalidPasswordException) {
            AppError.FileProtected
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (ignored: IOException) {
            AppError.ParseFailed
        } catch (ignored: RuntimeException) {
            AppError.ParseFailed
        } catch (ignored: OutOfMemoryError) {
            AppError.OutOfMemory
        }

    private suspend fun read(
        document: PDDocument,
        fromPage: Int,
        onPage: suspend (Int, Int, ParsedPage) -> Unit,
    ): AppError? {
        val total = document.numberOfPages
        if (total == 0) return AppError.ParseFailed
        if (total > MAX_PAGES) return AppError.FileTooLarge
        val stripper = PlacedTextStripper()
        for (number in fromPage..total) {
            stripper.startPage = number
            stripper.endPage = number
            stripper.glyphs.clear()
            val text = stripper.getText(document).trim()
            val page = document.getPage(number - 1)
            onPage(number, total, ParsedPage(text, PageLayout.lines(stripper.glyphs), PictureArea(page).share()))
        }
        return null
    }
}

/** Text in reading order, keeping where each character sat. */
private class PlacedTextStripper : PDFTextStripper() {
    val glyphs = mutableListOf<Glyph>()

    override fun writeString(
        text: String,
        textPositions: List<TextPosition>,
    ) {
        val box = currentPage.cropBox
        val width = box.width
        val height = box.height
        textPositions.forEach {
            val bottom = it.yDirAdj / height
            glyphs +=
                Glyph(it.unicode, it.xDirAdj / width, bottom - it.heightDir / height, (it.xDirAdj + it.widthDirAdj) / width, bottom)
        }
        super.writeString(text, textPositions)
    }
}

/** Adds up the area of the pictures drawn on a page; the drawing commands themselves are ignored. */
@Suppress("TooManyFunctions") // the engine requires every drawing command
private class PictureArea(
    page: PDPage,
) : PDFGraphicsStreamEngine(page) {
    private var area = 0f
    private var current = PointF()

    /** 0 to 1; a page whose drawing cannot be followed counts as having none. */
    fun share(): Float =
        runCatching {
            processPage(page)
            (area / (page.cropBox.width * page.cropBox.height)).coerceIn(0f, 1f)
        }.getOrDefault(0f)

    override fun drawImage(pdImage: PDImage) {
        val m = graphicsState.currentTransformationMatrix
        area += abs(m.scaleX * m.scaleY - m.shearX * m.shearY)
    }

    override fun appendRectangle(
        p0: PointF,
        p1: PointF,
        p2: PointF,
        p3: PointF,
    ) = Unit

    override fun clip(windingRule: Path.FillType) = Unit

    override fun moveTo(
        x: Float,
        y: Float,
    ) {
        current = PointF(x, y)
    }

    override fun lineTo(
        x: Float,
        y: Float,
    ) = moveTo(x, y)

    override fun curveTo(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        x3: Float,
        y3: Float,
    ) = moveTo(x3, y3)

    override fun getCurrentPoint(): PointF = current

    override fun closePath() = Unit

    override fun endPath() = Unit

    override fun strokePath() = Unit

    override fun fillPath(windingRule: Path.FillType) = Unit

    override fun fillAndStrokePath(windingRule: Path.FillType) = Unit

    override fun shadingFill(shadingName: COSName) = Unit
}
