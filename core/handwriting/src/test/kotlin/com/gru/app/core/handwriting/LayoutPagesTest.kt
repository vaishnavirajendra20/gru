package com.gru.app.core.handwriting

import com.gru.app.core.model.InkPoint
import com.gru.app.core.model.InkSheet
import com.gru.app.core.model.InkStroke
import com.gru.app.core.model.InkTool
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

private class Tally {
    var pages = 0
    var right = 0
    var parts = 0
    var found = 0
    var doubted = 0
    var wrongUndoubted = 0
}

/** Figures on pages made by `tools/hw_layout_pages.py`, kept outside the project. Skipped where they are not there. */
class LayoutPagesTest {
    @Test
    fun howOftenTheLinesOfRealHandwritingAreFound() {
        val pages = File(System.getenv("GRU_MODELS") ?: "-", "hwdata/layout-pages.txt")
        assumeTrue(pages.isFile)
        val tallies = sortedMapOf<String, Tally>()
        pages.readLines().forEach { row ->
            val (kind, drawn, expected) = row.split('\t')
            val strokes =
                drawn.split('|').map { stroke ->
                    val points = stroke.split(';').map { it.split(',') }
                    InkStroke(InkTool.PEN, -1, 3f, points.map { InkPoint(it[0].toFloat(), it[1].toFloat()) })
                }
            val wanted = expected.split('/').map { part -> part.split(',').map(String::toInt).toSet() }
            val layout = layout(InkSheet(strokes))
            val got = layout.segments.map { it.strokes }
            val tally = tallies.getOrPut(kind) { Tally() }
            val right = got == wanted
            tally.pages++
            tally.parts += wanted.size
            tally.found += wanted.count { it in got }
            if (right) tally.right++
            if (layout.ambiguous) tally.doubted++
            if (!right && !layout.ambiguous) tally.wrongUndoubted++
        }
        val report =
            tallies.entries.joinToString(",\n", "{\n", "\n}\n") { (kind, t) ->
                """ "$kind": {"pages": ${t.pages}, "pages_exact": ${t.right}, "parts": ${t.parts}, "parts_found": ${t.found}, """ +
                    """"pages_asking": ${t.doubted}, "wrong_without_asking": ${t.wrongUndoubted}}"""
            }
        File(System.getenv("GRU_MODELS"), "hwdata/layout-figures.json").writeText(report)
        println(report)
    }
}
