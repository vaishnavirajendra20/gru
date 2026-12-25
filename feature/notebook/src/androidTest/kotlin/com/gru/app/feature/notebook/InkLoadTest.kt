package com.gru.app.feature.notebook

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.model.InkPoint
import com.gru.app.core.model.InkSheet
import com.gru.app.core.model.InkStroke
import com.gru.app.core.model.InkTool
import com.gru.app.core.storage.FileStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.system.measureTimeMillis

private fun stroke(number: Int) =
    InkStroke(
        InkTool.PEN,
        -1,
        3.5f,
        List(40) { InkPoint((number % 90) * 10f + it, (number / 90) * 20f % 1400f, 0.5f, 0f, it * 4) },
        number + 1L,
    )

/** Many strokes, and strokes being saved while the process is killed (`tools/ink_kill_test.py`). */
class InkLoadTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val phase = InstrumentationRegistry.getArguments().getString("inkPhase")
    private val store = InkStore(FileStore(File(context.filesDir, "ink-load").apply { mkdirs() }).apply { ensureLayout() })

    @Test
    fun fiveThousandStrokesComeBackExactly() =
        runBlocking {
            val sheet = InkSheet(List(5000, ::stroke))
            val wrote =
                measureTimeMillis {
                    store.save("big", sheet)
                    store.flush()
                }
            val fresh = InkStore(FileStore(File(context.filesDir, "ink-load")))
            var read: InkSheet? = null
            val loaded = measureTimeMillis { read = fresh.load("big") }
            var drawn = 0L
            drawn = measureTimeMillis { inkPicture(sheet, 1000).recycle() }
            Log.i("InkLoad", "strokes=5000 write_ms=$wrote read_ms=$loaded draw_ms=$drawn")
            assertEquals(sheet, read)
        }

    @Test
    fun strokesSavedUntilTheProcessIsKilled() =
        runBlocking {
            assumeTrue(phase == "write")
            var sheet = InkSheet()
            repeat(Int.MAX_VALUE) {
                sheet = sheet.copy(strokes = sheet.strokes + stroke(it))
                store.save("killed", sheet)
                store.flush()
                Log.i("InkLoad", "saved=${it + 1}")
            }
        }

    @Test
    fun whatWasSavedBeforeTheKillIsAllThere() =
        runBlocking {
            assumeTrue(phase == "check")
            val expected = InstrumentationRegistry.getArguments().getString("inkSaved")!!.toInt()
            val strokes = store.load("killed")!!.strokes
            Log.i("InkLoad", "found=${strokes.size} expected_at_least=$expected")
            assertEquals(List(maxOf(strokes.size, expected), ::stroke), strokes)
        }
}
