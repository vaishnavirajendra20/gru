package com.gru.app.feature.notebook

import android.annotation.SuppressLint
import android.view.MotionEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.gru.app.core.model.InkPoint
import com.gru.app.core.model.InkSheet
import kotlin.math.hypot

private const val MOST_ZOOM = 6f
private const val NO_POINTER = -1

/** Where the sheet is on screen: [scale] pixels to a sheet unit, its top left corner at [offset]. */
class InkViewport {
    var scale by mutableFloatStateOf(0f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    private var width = 0f
    private var height = 0f

    /** Called with the size of the area the sheet is shown in; the sheet starts as wide as that. */
    fun fit(
        areaWidth: Float,
        areaHeight: Float,
        sheet: InkSheet,
    ) {
        val fitted = areaWidth / InkSheet.WIDTH
        val zoomed = if (width == 0f) 1f else scale * InkSheet.WIDTH / width
        width = areaWidth
        height = areaHeight
        scale = fitted * zoomed
        move(Offset.Zero, 1f, Offset.Zero, sheet)
    }

    /** Zooms by [zoom] about [about] and pans by [pan], keeping the sheet on screen. */
    fun move(
        pan: Offset,
        zoom: Float,
        about: Offset,
        sheet: InkSheet,
    ) {
        if (width == 0f) return
        val fitted = width / InkSheet.WIDTH
        val next = (scale * zoom).coerceIn(fitted, fitted * MOST_ZOOM)
        val moved = about - (about - offset) * (next / scale) + pan
        scale = next
        offset =
            Offset(
                moved.x.coerceIn(minOf(width - InkSheet.WIDTH * next, 0f), 0f),
                moved.y.coerceIn(minOf(height - sheet.height * next, 0f), 0f),
            )
    }

    fun toSheet(at: Offset): Offset = (at - offset) / scale
}

/**
 * Sorts touches into writing and moving (plan T4.7.1, T4.7.3). A pen always writes. A finger moves and zooms the
 * sheet, or writes when [fingerDraws] is on. While the pen is down nothing else counts, so a resting palm draws
 * nothing and moves nothing.
 */
class InkTouch(
    private val session: InkSession,
    private val viewport: InkViewport,
) {
    var fingerDraws by mutableStateOf(false)
    private var writer = NO_POINTER
    private var pen = false
    private var downAt = 0L
    private var centre = Offset.Zero
    private var spread = 0f

    fun on(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> down(event, event.actionIndex)
            MotionEvent.ACTION_MOVE -> move(event)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> up(event, event.actionIndex)
            MotionEvent.ACTION_CANCEL -> drop()
        }
        return true
    }

    private fun down(
        event: MotionEvent,
        index: Int,
    ) {
        val type = event.getToolType(index)
        val isPen = type == MotionEvent.TOOL_TYPE_STYLUS || type == MotionEvent.TOOL_TYPE_ERASER
        when {
            pen -> {
                return
            }

            isPen || (fingerDraws && event.pointerCount == 1) -> {
                pen = isPen
                writer = event.getPointerId(index)
                downAt = event.eventTime
                val button = event.buttonState and MotionEvent.BUTTON_STYLUS_PRIMARY != 0
                session.begin(point(event, index), type == MotionEvent.TOOL_TYPE_ERASER || button)
            }

            else -> {
                // A second finger means the first was never writing.
                drop()
                hold(event, without = NO_POINTER)
            }
        }
    }

    private fun move(event: MotionEvent) {
        val index = event.findPointerIndex(writer)
        if (index >= 0) {
            repeat(event.historySize) { session.extend(point(event, index, it)) }
            session.extend(point(event, index))
        } else if (spread >= 0f) {
            val was = centre
            val wasSpread = spread
            hold(event, without = NO_POINTER)
            val zoom = if (wasSpread > 0f && spread > 0f) spread / wasSpread else 1f
            viewport.move(centre - was, zoom, was, session.shown)
        }
    }

    // The flag is a plain number: a system older than the one that added it never sets it.
    @SuppressLint("InlinedApi")
    private fun up(
        event: MotionEvent,
        index: Int,
    ) {
        if (event.getPointerId(index) == writer) {
            val palm = event.flags and MotionEvent.FLAG_CANCELED != 0
            if (palm) session.cancel() else lift(point(event, index))
            writer = NO_POINTER
            pen = false
            spread = -1f
        } else if (writer == NO_POINTER) {
            hold(event, without = index)
        }
    }

    /** The line ends where the pen left the sheet. */
    private fun lift(at: InkPoint) {
        val last = session.live.lastOrNull()
        if (last != null && (last.x != at.x || last.y != at.y)) session.extend(at)
        session.end()
    }

    private fun drop() {
        if (writer != NO_POINTER) session.cancel()
        writer = NO_POINTER
        pen = false
    }

    /** Remembers where the fingers are and how far apart. */
    private fun hold(
        event: MotionEvent,
        without: Int,
    ) {
        val at = (0 until event.pointerCount).filter { it != without }.map { Offset(event.getX(it), event.getY(it)) }
        if (at.isEmpty()) return
        centre = at.fold(Offset.Zero, Offset::plus) / at.size.toFloat()
        spread = at.map { hypot(it.x - centre.x, it.y - centre.y) }.average().toFloat()
    }

    private fun point(
        event: MotionEvent,
        index: Int,
        history: Int = -1,
    ): InkPoint {
        val past = history >= 0
        val at =
            viewport.toSheet(
                if (past) {
                    Offset(event.getHistoricalX(index, history), event.getHistoricalY(index, history))
                } else {
                    Offset(event.getX(index), event.getY(index))
                },
            )
        // Only a pen says how hard it presses; a finger writes at full width.
        val pressure =
            when {
                !pen -> 1f
                past -> event.getHistoricalPressure(index, history)
                else -> event.getPressure(index)
            }
        val tilt =
            if (past) {
                event.getHistoricalAxisValue(MotionEvent.AXIS_TILT, index, history)
            } else {
                event.getAxisValue(MotionEvent.AXIS_TILT, index)
            }
        val time = (if (past) event.getHistoricalEventTime(history) else event.eventTime) - downAt
        return InkPoint(at.x, at.y, pressure.coerceIn(0f, 1f), tilt, time.toInt())
    }
}
