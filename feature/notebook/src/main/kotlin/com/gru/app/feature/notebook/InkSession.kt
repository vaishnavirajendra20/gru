package com.gru.app.feature.notebook

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.gru.app.core.model.InkEdit
import com.gru.app.core.model.InkHistory
import com.gru.app.core.model.InkPoint
import com.gru.app.core.model.InkSheet
import com.gru.app.core.model.InkStroke
import com.gru.app.core.model.InkTool

/** What touching the sheet does. ERASER takes whole strokes, RUBBER only what it passes over. */
enum class InkMode { PEN, HIGHLIGHTER, ERASER, RUBBER, LASSO }

internal const val ERASER_RADIUS = 14f
private const val HIGHLIGHTER_TIMES = 7f

/**
 * One sitting at a drawing: the chosen pen, the line being drawn, what is selected, and undo. [changed] is told of
 * every change to the drawing, so that it is saved.
 */
class InkSession(
    start: InkSheet,
    private val now: () -> Long,
    private val changed: (InkSheet) -> Unit,
) {
    private var history by mutableStateOf(InkHistory(start))

    var mode by mutableStateOf(InkMode.PEN)
        private set
    var colour by mutableIntStateOf(InkColours.first().second)
    var width by mutableStateOf(InkWidths[1])
    var selected by mutableStateOf(emptySet<Int>())
        private set

    /** The drawing as it looks now, with any erasing or moving still under way. */
    var shown by mutableStateOf(start)
        private set

    /** Counts changes to [live], so that the screen draws it again. */
    var drawn by mutableIntStateOf(0)
        private set

    /** The points of the line, loop or eraser path being drawn. */
    val live = mutableListOf<InkPoint>()
    private var doing: InkMode? = null
    private var movingFrom: InkPoint? = null
    private var startedAt = 0L

    val canUndo get() = history.canUndo
    val canRedo get() = history.canRedo

    /** The line being drawn as a stroke, for showing it; null when the eraser, lasso or nothing is at work. */
    val line: InkStroke?
        get() =
            when (doing) {
                InkMode.PEN -> InkStroke(InkTool.PEN, colour, width, live, startedAt)
                InkMode.HIGHLIGHTER -> InkStroke(InkTool.HIGHLIGHTER, colour, width * HIGHLIGHTER_TIMES, live, startedAt)
                else -> null
            }

    val loop: List<InkPoint> get() = if (doing == InkMode.LASSO && movingFrom == null) live else emptyList()

    fun choose(wanted: InkMode) {
        mode = wanted
        if (wanted != InkMode.LASSO) selected = emptySet()
    }

    /** [erasing] is the pen's own eraser end or button, whatever pen is chosen. */
    fun begin(
        at: InkPoint,
        erasing: Boolean = false,
    ) {
        cancel()
        doing = if (erasing) InkMode.ERASER else mode
        startedAt = now()
        movingFrom = at.takeIf { doing == InkMode.LASSO && holds(history.now, selected, it) }
        if (doing == InkMode.LASSO && movingFrom == null) selected = emptySet()
        extend(at)
    }

    fun extend(at: InkPoint) {
        val tool = doing ?: return
        live += at
        val from = movingFrom
        if (from != null) {
            shown = InkEdit.move(history.now, selected, at.x - from.x, at.y - from.y)
        } else if (tool == InkMode.ERASER || tool == InkMode.RUBBER) {
            val path = live.takeLast(2)
            val strokes =
                if (tool == InkMode.ERASER) {
                    InkEdit.erase(shown.strokes, path, ERASER_RADIUS)
                } else {
                    InkEdit.rub(shown.strokes, path, ERASER_RADIUS)
                }
            shown = shown.copy(strokes = strokes)
        }
        drawn++
    }

    fun end() {
        val drawn = line?.let { it.copy(points = it.points.toList()) }
        when {
            drawn != null -> commit(history.now.copy(strokes = history.now.strokes + drawn))
            doing == InkMode.LASSO && movingFrom == null -> selected = InkEdit.inside(history.now.strokes, live)
            else -> commit(shown)
        }
        cancel()
    }

    /** Drops what is being drawn, as when a palm turns out to be resting on the screen. */
    fun cancel() {
        doing = null
        movingFrom = null
        live.clear()
        shown = history.now
        drawn++
    }

    fun undo() = turn(history.undo())

    fun redo() = turn(history.redo())

    fun deleteSelected() {
        val kept = history.now.strokes.filterIndexed { i, _ -> i !in selected }
        selected = emptySet()
        commit(history.now.copy(strokes = kept))
    }

    fun addSpace() = commit(history.now.copy(height = (history.now.height + InkSheet.MORE_HEIGHT).coerceAtMost(InkSheet.MOST_HEIGHT)))

    private fun commit(sheet: InkSheet) = turn(history.change(InkEdit.keeping(history.now, sheet)))

    private fun turn(to: InkHistory) {
        if (to.now != history.now) changed(to.now)
        // After an undo the chosen numbers would name other strokes.
        if (to.now.strokes.size != history.now.strokes.size) selected = emptySet()
        history = to
        shown = to.now
    }
}

private fun holds(
    sheet: InkSheet,
    chosen: Set<Int>,
    point: InkPoint,
): Boolean {
    val box = InkEdit.bounds(sheet.strokes.filterIndexed { i, _ -> i in chosen }) ?: return false
    return point.x in box.left..box.right && point.y in box.top..box.bottom
}

/** The pens on offer: a name for each and its colour. */
val InkColours =
    listOf(
        R.string.ink_black to 0xFF1B1B1F.toInt(),
        R.string.ink_blue to 0xFF1A56C4.toInt(),
        R.string.ink_red to 0xFFC62828.toInt(),
        R.string.ink_green to 0xFF2E7D32.toInt(),
    )

/** Line widths in sheet units: fine, medium, thick. */
val InkWidths = listOf(2f, 3.5f, 6f)
