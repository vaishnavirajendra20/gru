package com.gru.app.core.ingestion

import android.content.Context
import com.gru.app.core.model.AppError
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.IOException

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
        onPage: suspend (number: Int, total: Int, text: String) -> Unit,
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
        onPage: suspend (Int, Int, String) -> Unit,
    ): AppError? {
        val total = document.numberOfPages
        if (total == 0) return AppError.ParseFailed
        if (total > MAX_PAGES) return AppError.FileTooLarge
        val stripper = PDFTextStripper()
        for (number in fromPage..total) {
            stripper.startPage = number
            stripper.endPage = number
            onPage(number, total, stripper.getText(document).trim())
        }
        return null
    }
}
