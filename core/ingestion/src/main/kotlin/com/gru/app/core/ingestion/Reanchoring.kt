package com.gru.app.core.ingestion

import com.gru.app.core.database.AnnotationStore
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentPage
import com.gru.app.core.model.PageAnnotation
import com.gru.app.core.storage.FileStore
import java.io.File
import kotlin.math.abs

// This much matching text around the words, or words this long, is enough to say they are the same place.
private const val ENOUGH_AROUND = 8
private const val LONG_ENOUGH = 24

/** A place on a new page that holds the words of an annotation. */
private class Candidate(
    val page: Int,
    val text: PageText,
    val range: IntRange,
    val around: Int,
)

/**
 * Where [annotation] is in the pages of a new version (plan T4.4.3), matched by its words, what is around them and
 * where it was. Null when the words are gone, or are too short to be sure of without their surroundings: the student
 * is told rather than shown a highlight on the wrong words.
 */
suspend fun reanchor(
    annotation: PageAnnotation,
    version: Int,
    pages: List<DocumentPage>,
    text: suspend (page: Int) -> PageText,
): PageAnnotation? {
    val candidates =
        pages
            // The stored text narrows the search, so that only likely pages are laid out.
            .filter { TextMatches.locate(it.text.lowercase(), annotation.text.lowercase()) != null }
            .flatMap { page ->
                val laid = text(page.number)
                laid.find(annotation.text).map { range ->
                    val around =
                        annotation.before.commonSuffixWith(laid.before(range)).length +
                            annotation.after.commonPrefixWith(laid.after(range)).length
                    Candidate(page.number, laid, range, around)
                }
            }
    val best =
        candidates.minWithOrNull(
            compareByDescending<Candidate> { it.around }
                .thenBy { abs(it.page - annotation.page) }
                .thenBy { distance(annotation, it) },
        ) ?: return null
    val surrounded = annotation.before.length + annotation.after.length
    val sure =
        best.around >= minOf(ENOUGH_AROUND, surrounded) ||
            annotation.text.count { !it.isWhitespace() } >= LONG_ENOUGH
    val boxes = best.text.boxes(best.range)
    if (!sure || boxes.isEmpty()) return null
    return annotation.copy(
        version = version,
        page = best.page,
        boxes = boxes,
        before = best.text.before(best.range),
        after = best.text.after(best.range),
    )
}

private fun distance(
    annotation: PageAnnotation,
    candidate: Candidate,
): Float {
    val was = annotation.boxes.firstOrNull() ?: return 0f
    val now = candidate.text.boxes(candidate.range).firstOrNull() ?: return Float.MAX_VALUE
    return abs(now.top - was.top) + abs(now.left - was.left)
}

/** Moves a document's annotations onto its current version, after a file was replaced or read again. */
class Reanchoring(
    private val store: DocumentStore,
    private val annotations: AnnotationStore,
    private val files: FileStore,
    private val chars: (File, Int) -> List<PageChar> = PdfPassageLocator::chars,
) {
    suspend fun run(document: Document) {
        // Those that could not be found last time are tried again.
        val behind = annotations.of(document.id).filter { it.version < document.version }
        if (behind.isEmpty()) return
        val pages = store.pages(document.id, document.version)
        val laid = mutableMapOf<Int, PageText>()
        val pdf = files.readerPdf(document)
        behind.forEach { annotation ->
            val moved =
                reanchor(annotation, document.version, pages) { page ->
                    laid.getOrPut(page) { readPageText(store, document, page, pdf, chars) }
                }
            if (moved != null) annotations.save(moved)
        }
    }
}
