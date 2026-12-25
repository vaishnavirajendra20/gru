package com.gru.app.core.ingestion

import com.gru.app.core.aiapi.Box
import com.gru.app.core.aiapi.ImageRef
import com.gru.app.core.aiapi.MathInput
import com.gru.app.core.aiapi.MathRecognitionProvider
import com.gru.app.core.aiapi.TextBlock
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.Latex
import com.gru.app.core.model.UntrustedText

/** Below this the formula reader is guessing, and the line reader's words are kept (chosen by measurement, D-073). */
private const val SURE_ENOUGH = 0.9f
private const val PIECE = 8
private const val NEAR = 0.5f
private const val ROOM = 0.15f

private class Read(
    val line: TextBlock,
    val latex: String,
)

/**
 * Reads the lines of a scanned page that look like formulas a second time with a reader made for them (plan T6.6.3).
 * The line reader loses fractions, powers and roots; this keeps them.
 */
internal class FormulaPass(
    private val reader: MathRecognitionProvider,
) {
    /** [lines] with each formula it could read written in symbols, and the LaTeX behind each of those. */
    suspend fun read(
        image: ImageRef,
        lines: List<TextBlock>,
    ): Pair<List<TextBlock>, Map<String, String>> {
        val read = mutableMapOf<TextBlock, Read>()
        val absorbed = mutableSetOf<TextBlock>()
        // Longest first: the body of a fraction takes in the pieces above and below it.
        for (line in lines.sortedByDescending { it.text.raw.length }.filter { PageLayout.isFormula(it.text.raw) }) {
            val box = line.box?.takeIf { line !in absorbed } ?: continue
            val pieces = lines.filter { it !== line && it !in absorbed && it !in read && isPieceOf(box, it) }
            whole(image, line, pieces.mapNotNull { it.box }.fold(box, ::around))?.let {
                read[line] = it
                absorbed += pieces
            }
        }
        val written = lines.filterNot { it in absorbed }.map { read[it]?.line ?: it }
        return written to read.values.associate { it.line.text.raw to it.latex }
    }

    /** [line] as the formula reader has it, covering [box]; null when it made nothing of it. */
    private suspend fun whole(
        image: ImageRef,
        line: TextBlock,
        box: Box,
    ): Read? {
        val latex = formula(image, box) ?: return null
        val written = Latex.symbols(latex)
        if (written.isBlank()) return null
        return Read(TextBlock(UntrustedText(written), box, line.confidence), latex)
    }

    /** A short scrap just above or below [box] and inside its width: the other half of a fraction, or a limit. */
    private fun isPieceOf(
        box: Box,
        other: TextBlock,
    ): Boolean {
        val piece = other.box ?: return false
        val height = box.bottom - box.top
        val gap = maxOf(piece.top - box.bottom, box.top - piece.bottom)
        val middle = (piece.left + piece.right) / 2
        val inside = middle > box.left - height && middle < box.right + height
        return other.text.raw.length <= PIECE && inside && gap < height * NEAR
    }

    private fun around(
        a: Box,
        b: Box,
    ) = Box(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom))

    suspend fun release() = reader.release()

    /** The LaTeX of what is in [box], or null when the reader is not sure of it. */
    private suspend fun formula(
        image: ImageRef,
        box: Box,
    ): String? {
        // The line finder cuts close. A little room keeps the tops and tails of letters, but now and then it is what
        // throws the reader, so the box as it is gets a second try.
        val room = (box.bottom - box.top) * ROOM
        val wider = Box(box.left - room, box.top - room, box.right + room, box.bottom + room)
        return sure(image, wider) ?: sure(image, box)
    }

    private suspend fun sure(
        image: ImageRef,
        region: Box,
    ): String? {
        val made = reader.recognize(MathInput.Image(image, region)) as? AppResult.Ok
        return made
            ?.value
            ?.firstOrNull()
            ?.takeIf { it.confidence >= SURE_ENOUGH }
            ?.text
            ?.raw
    }
}
