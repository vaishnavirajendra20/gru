package com.gru.app.core.equations

import android.os.Debug
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

private const val WAIT_SECONDS = 20L

/** Drawing equations from the bundled KaTeX with the network blocked, and how long it takes (plan T6.6.1). */
class EquationViewTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun everyEquationIsDrawnOffline() {
        val truth =
            JSONArray(
                instrumentation.context.assets
                    .open("truth.json")
                    .bufferedReader()
                    .readText(),
            )
        val drawn = LinkedBlockingQueue<Int>()
        lateinit var view: EquationView
        val before = Debug.getNativeHeapAllocatedSize()
        val start = System.nanoTime()
        instrumentation.runOnMainSync {
            view = EquationView(instrumentation.targetContext) { drawn.put(it ?: -1) }
            view.layout(0, 0, 1000, 300)
            view.show(truth.getString(0), 0)
        }
        val first = drawn.poll(WAIT_SECONDS, TimeUnit.SECONDS)
        val load = (System.nanoTime() - start) / 1_000_000
        assertTrue("first equation not drawn: $first", first != null && first > 0)
        val times = mutableListOf<Long>()
        var right = 1
        for (i in 1 until truth.length()) {
            val from = System.nanoTime()
            instrumentation.runOnMainSync { view.show(truth.getString(i), 0) }
            if ((drawn.poll(WAIT_SECONDS, TimeUnit.SECONDS) ?: -1) > 0) right++
            times += (System.nanoTime() - from) / 1_000_000
        }
        times.sort()
        val native = (Debug.getNativeHeapAllocatedSize() - before) / 1024
        println(
            "KATEX drawn=$right of=${truth.length()} load=$load ms p50=${times[times.size / 2]} ms max=${times.last()} ms native=$native KB",
        )
        assertEquals(truth.length(), right)
    }

    @Test
    fun brokenLatexIsReportedAndNothingInItRuns() {
        val drawn = LinkedBlockingQueue<Int>()
        instrumentation.runOnMainSync {
            val view = EquationView(instrumentation.targetContext) { drawn.put(it ?: -1) }
            view.layout(0, 0, 1000, 300)
            view.show("\\frac{'); alert(1); ('", 0)
        }
        assertEquals(-1, drawn.poll(WAIT_SECONDS, TimeUnit.SECONDS))
        assertNull(drawn.poll())
    }
}
