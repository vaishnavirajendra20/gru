package com.gru.app.core.ingestion

import com.gru.app.core.common.AppResult
import com.gru.app.core.model.AppError
import com.gru.app.core.model.DocumentType

/** Decides what a file is from its first bytes, and from its name only where the bytes cannot tell. */
object TypeDetector {
    /** Enough of the start of a file for [detect]. */
    const val HEAD_BYTES = 12

    private const val MEGABYTE = 1024L * 1024
    private const val PDF_MEGABYTES = 100
    private const val OFFICE_MEGABYTES = 50
    private const val IMAGE_MEGABYTES = 30
    private const val TEXT_MEGABYTES = 5

    /** "WEBP" follows "RIFF" and four bytes of length. */
    private const val WEBP_AT = 8

    private val PDF = "%PDF-".toByteArray()
    private val JPEG = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
    private val PNG = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte())
    private val ZIP = byteArrayOf('P'.code.toByte(), 'K'.code.toByte())

    /** The old Office container, which password-protected Office files also use. */
    private val OLE = byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte())

    private val NAMED_BY_CONTENT = setOf("pdf", "jpg", "jpeg", "png", "webp")

    fun detect(
        head: ByteArray,
        name: String,
    ): AppResult<DocumentType> {
        val extension = name.substringAfterLast('.', "").lowercase()
        val type =
            when {
                head.startsWith(PDF) -> DocumentType.PDF
                isImage(head) -> DocumentType.IMAGE
                head.startsWith(OLE) -> return AppResult.Err(AppError.FileProtected)
                head.startsWith(ZIP) -> office(extension)
                extension == "txt" -> DocumentType.TEXT
                extension == "md" || extension == "markdown" -> DocumentType.MARKDOWN
                else -> null
            }
        // A file named as a kind that can be read, whose contents are not that kind, is damaged.
        val unread = if (extension in NAMED_BY_CONTENT) AppError.ParseFailed else AppError.UnsupportedFormat
        return type?.let { AppResult.Ok(it) } ?: AppResult.Err(unread)
    }

    fun maxBytes(type: DocumentType): Long =
        when (type) {
            DocumentType.PDF -> PDF_MEGABYTES * MEGABYTE
            DocumentType.DOCX, DocumentType.SLIDES -> OFFICE_MEGABYTES * MEGABYTE
            DocumentType.IMAGE -> IMAGE_MEGABYTES * MEGABYTE
            DocumentType.TEXT, DocumentType.MARKDOWN -> TEXT_MEGABYTES * MEGABYTE
        }

    private fun office(extension: String) =
        when (extension) {
            "docx" -> DocumentType.DOCX
            "pptx" -> DocumentType.SLIDES
            else -> null
        }

    private fun isImage(head: ByteArray) =
        head.startsWith(JPEG) || head.startsWith(PNG) ||
            (head.startsWith("RIFF".toByteArray()) && head.startsWith("WEBP".toByteArray(), WEBP_AT))

    private fun ByteArray.startsWith(
        prefix: ByteArray,
        at: Int = 0,
    ) = size >= at + prefix.size && prefix.indices.all { this[at + it] == prefix[it] }
}
