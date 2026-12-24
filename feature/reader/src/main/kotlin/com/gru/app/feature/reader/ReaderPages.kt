package com.gru.app.feature.reader

import android.graphics.Bitmap
import android.util.LruCache
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.ingestion.PageText
import com.gru.app.core.ingestion.PdfPages
import com.gru.app.core.ingestion.PdfPassageLocator
import com.gru.app.core.model.BlockType
import com.gru.app.core.model.Document
import com.gru.app.core.model.PageSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File

// The picture cache never takes more than an eighth of what the app may use, or this.
private const val CACHE_SHARE = 8
private const val CACHE_MOST = 48L * 1024 * 1024
private const val TEXTS = 12

/** A square of a zoomed page: [column] and [row] of the page drawn [pageWidth] pixels wide. */
data class Tile(
    val page: Int,
    val pageWidth: Int,
    val column: Int,
    val row: Int,
)

/** The side of a tile in pixels. */
const val TILE = 512

/**
 * The pages of the open file, as pictures and as text. Pictures are kept in a cache with a fixed size in bytes, so a
 * long or a much zoomed document takes no more memory than a short one.
 */
internal class ReaderPages(
    private val store: DocumentStore,
) : Closeable {
    private var pdf: PdfPages? = null
    private var file: File? = null
    private var document: Document? = null

    private val pictures =
        object : LruCache<Any, Bitmap>(minOf(Runtime.getRuntime().maxMemory() / CACHE_SHARE, CACHE_MOST).toInt()) {
            override fun sizeOf(
                key: Any,
                value: Bitmap,
            ) = value.allocationByteCount
        }
    private val texts = LruCache<Int, PageText>(TEXTS)

    val count: Int get() = pdf?.count ?: 0

    /** Height over width for each page. */
    var shapes: List<Float> = emptyList()
        private set

    suspend fun open(
        found: Document,
        readerPdf: File,
    ) = withContext(Dispatchers.IO) {
        document = found
        file = readerPdf
        pdf = PdfPages.open(readerPdf)
        shapes = List(count) { pdf?.shape(it) ?: A4_HEIGHT }
    }

    /** [index] starts at 0. */
    suspend fun picture(
        index: Int,
        width: Int,
    ): Bitmap? =
        cached(index to width) {
            pdf?.render(index, width)
        }

    suspend fun tile(tile: Tile): Bitmap? =
        cached(tile) {
            pdf?.tile(tile.page, tile.pageWidth, tile.column * TILE, tile.row * TILE, TILE)
        }

    private suspend fun cached(
        key: Any,
        draw: () -> Bitmap?,
    ): Bitmap? = pictures.get(key) ?: withContext(Dispatchers.Default) { draw()?.also { pictures.put(key, it) } }

    /** The characters of [page] (from 1). Recognised pages use the lines saved when the file was imported. */
    suspend fun text(page: Int): PageText =
        texts.get(page) ?: withContext(Dispatchers.IO) {
            read(page).also { texts.put(page, it) }
        }

    private suspend fun read(page: Int): PageText {
        val open = document ?: return PageText(emptyList())
        val scanned = store.pages(open.id).any { it.number == page && it.source == PageSource.OCR }
        if (scanned) return PageText.ofLines(store.blocks(open.id, page).filter { it.type == BlockType.LINE })
        return PageText(file?.let { PdfPassageLocator.chars(it, page) }.orEmpty())
    }

    override fun close() {
        pdf?.close()
        pictures.evictAll()
    }

    companion object {
        const val A4_HEIGHT = 1.414f
    }
}
