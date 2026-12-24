package com.gru.app.feature.notebook

import android.graphics.Color
import android.view.InputDevice
import android.view.MotionEvent
import android.view.MotionEvent.PointerCoords
import android.view.MotionEvent.PointerProperties
import androidx.compose.ui.geometry.Offset
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.model.InkPoint
import com.gru.app.core.model.InkSheet
import com.gru.app.core.model.InkStroke
import com.gru.app.core.model.InkTool
import com.gru.app.core.storage.FileStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private class Finger(
    val id: Int,
    val x: Float,
    val y: Float,
    val tool: Int = MotionEvent.TOOL_TYPE_FINGER,
    val pressure: Float = 1f,
)

/** Pen and finger events as Android delivers them, without a pen: what writes, what moves, and what is kept. */
class InkTest {
    private val saved = mutableListOf<InkSheet>()
    private val session = InkSession(InkSheet(), { 0L }) { saved += it }
    private val viewport = InkViewport()

    // A sheet shown 500 pixels wide: a unit is half a pixel.
    private val touch = InkTouch(session, viewport).also { viewport.fit(500f, 500f, session.shown) }
    private var time = 0L

    private fun send(
        action: Int,
        vararg pointers: Finger,
        flags: Int = 0,
    ) {
        val properties =
            Array(pointers.size) { i ->
                PointerProperties().apply {
                    id = pointers[i].id
                    toolType = pointers[i].tool
                }
            }
        val coords =
            Array(pointers.size) { i ->
                PointerCoords().apply {
                    x = pointers[i].x
                    y = pointers[i].y
                    pressure = pointers[i].pressure
                }
            }
        time += 8
        val event =
            MotionEvent.obtain(
                0,
                time,
                action,
                pointers.size,
                properties,
                coords,
                0,
                0,
                1f,
                1f,
                0,
                0,
                InputDevice.SOURCE_TOUCHSCREEN,
                flags,
            )
        touch.on(event)
        event.recycle()
    }

    private fun second(action: Int) = action or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)

    private fun pen(
        x: Float,
        y: Float,
        pressure: Float = 0.5f,
    ) = Finger(1, x, y, MotionEvent.TOOL_TYPE_STYLUS, pressure)

    @Test
    fun aPenWritesWithItsPressureAndTime() {
        send(MotionEvent.ACTION_DOWN, pen(10f, 20f, 0.2f))
        send(MotionEvent.ACTION_MOVE, pen(30f, 20f, 0.8f))
        send(MotionEvent.ACTION_UP, pen(40f, 20f, 0.4f))

        val points =
            saved
                .single()
                .strokes
                .single()
                .points
        val expected = listOf(InkPoint(20f, 40f, 0.2f, 0f, 0), InkPoint(60f, 40f, 0.8f, 0f, 8), InkPoint(80f, 40f, 0.4f, 0f, 16))
        assertEquals(expected, points)
    }

    @Test
    fun aPalmRestingWhileThePenWritesDoesNothing() {
        send(MotionEvent.ACTION_DOWN, pen(10f, 10f))
        send(second(MotionEvent.ACTION_POINTER_DOWN), pen(10f, 10f), Finger(2, 300f, 300f))
        send(MotionEvent.ACTION_MOVE, pen(50f, 10f), Finger(2, 320f, 340f))
        send(second(MotionEvent.ACTION_POINTER_UP), pen(50f, 10f), Finger(2, 320f, 340f))
        send(MotionEvent.ACTION_UP, pen(50f, 10f))

        assertEquals(
            2,
            saved
                .single()
                .strokes
                .single()
                .points.size,
        )
        assertEquals(Offset.Zero, viewport.offset)
    }

    @Test
    fun aTouchTheSystemCallsAccidentalLeavesNoInk() {
        touch.fingerDraws = true
        send(MotionEvent.ACTION_DOWN, Finger(1, 10f, 10f))
        send(MotionEvent.ACTION_MOVE, Finger(1, 90f, 10f))
        send(MotionEvent.ACTION_UP, Finger(1, 90f, 10f), flags = MotionEvent.FLAG_CANCELED)

        assertTrue(saved.isEmpty() && session.shown.strokes.isEmpty())
    }

    @Test
    fun aFingerMovesTheSheetAndTwoZoomItUnlessFingersWrite() {
        send(MotionEvent.ACTION_DOWN, Finger(1, 200f, 300f))
        send(MotionEvent.ACTION_MOVE, Finger(1, 200f, 200f))
        send(MotionEvent.ACTION_UP, Finger(1, 200f, 200f))
        assertEquals(-100f, viewport.offset.y, 0.01f)

        send(MotionEvent.ACTION_DOWN, Finger(1, 200f, 200f))
        send(second(MotionEvent.ACTION_POINTER_DOWN), Finger(1, 200f, 200f), Finger(2, 300f, 200f))
        send(MotionEvent.ACTION_MOVE, Finger(1, 150f, 200f), Finger(2, 350f, 200f))
        send(second(MotionEvent.ACTION_POINTER_UP), Finger(1, 150f, 200f), Finger(2, 350f, 200f))
        send(MotionEvent.ACTION_UP, Finger(1, 150f, 200f))

        assertEquals(1f, viewport.scale, 0.01f)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun thePensEraserEndRubsOutWhateverIsChosen() {
        send(MotionEvent.ACTION_DOWN, pen(10f, 100f))
        send(MotionEvent.ACTION_UP, pen(10f, 100f))
        val eraser = Finger(1, 10f, 100f, MotionEvent.TOOL_TYPE_ERASER)
        send(MotionEvent.ACTION_DOWN, eraser)
        send(MotionEvent.ACTION_UP, eraser)

        assertTrue(saved.last().strokes.isEmpty())
        session.undo()
        assertEquals(1, session.shown.strokes.size)
    }

    @Test
    fun aLoopChoosesInkThatCanThenBeDraggedAndDeleted() {
        send(MotionEvent.ACTION_DOWN, pen(100f, 100f))
        send(MotionEvent.ACTION_UP, pen(100f, 100f))
        session.choose(InkMode.LASSO)
        send(MotionEvent.ACTION_DOWN, pen(50f, 50f))
        listOf(150f to 50f, 150f to 150f, 50f to 150f).forEach { (x, y) -> send(MotionEvent.ACTION_MOVE, pen(x, y)) }
        send(MotionEvent.ACTION_UP, pen(50f, 50f))
        assertEquals(setOf(0), session.selected)

        send(MotionEvent.ACTION_DOWN, pen(100f, 100f))
        send(MotionEvent.ACTION_MOVE, pen(125f, 100f))
        send(MotionEvent.ACTION_UP, pen(125f, 100f))
        assertEquals(
            250f,
            session.shown.strokes
                .single()
                .points
                .first()
                .x,
            0.01f,
        )

        session.deleteSelected()
        assertTrue(session.shown.strokes.isEmpty())
    }

    @Test
    fun savedInkIsReadBackExactlyAndADamagedFileIsNotRead() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val files = FileStore(File(context.cacheDir, "ink").apply { deleteRecursively() }).apply { ensureLayout() }
            val stroke = InkStroke(InkTool.PEN, Color.BLACK, 3f, listOf(InkPoint(1.5f, 2.25f, 0.3f, 0.1f, 4)), 99)
            val store = InkStore(files)
            var after = 0
            (1..20).forEach { n -> store.save("n/a", InkSheet(List(n) { stroke }), if (n == 1) ({ after++ }) else null) }
            store.flush()

            assertEquals(InkSheet(List(20) { stroke }), InkStore(files).load("n/a"))
            File(context.cacheDir, "ink/notebooks/n/a").writeText("not ink")
            assertEquals(null, InkStore(files).load("n/a"))
            assertNotEquals(null, store.load("n/a"))
        }

    @Test
    fun theDrawingIsOnThePictureWhereItWasDrawn() {
        val line = InkStroke(InkTool.PEN, Color.BLACK, 20f, listOf(InkPoint(100f, 100f), InkPoint(900f, 100f)))
        val picture = inkPicture(InkSheet(listOf(line)), 500)

        assertEquals(Color.BLACK, picture.getPixel(250, 50))
        assertEquals(Color.WHITE, picture.getPixel(250, 200))
    }
}
