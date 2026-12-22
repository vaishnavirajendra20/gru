package com.gru.app.core.device

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MemoryPressureTest {
    @Test
    fun flowReportsPressureAndUnregistersWhenCancelled() =
        runTest {
            var listener: ((Int) -> Unit)? = null
            val source =
                TrimSource { onTrim ->
                    listener = onTrim
                    return@TrimSource { listener = null }
                }
            val seen = mutableListOf<MemoryPressure>()
            val job = launch(UnconfinedTestDispatcher(testScheduler)) { memoryPressureFlow(source).toList(seen) }
            listOf(10, 20, 15).forEach { listener?.invoke(it) }
            job.cancel()
            job.join()

            assertEquals(listOf(MemoryPressure.LOW, MemoryPressure.CRITICAL), seen)
            assertNull(listener)
        }

    @Test
    fun thermalCodesAreMapped() {
        val expected = listOf(ThermalStatus.NONE, ThermalStatus.SEVERE, ThermalStatus.CRITICAL, ThermalStatus.UNKNOWN)
        assertEquals(expected, listOf(0, 3, 5, 9).map(::thermalFor))
    }
}
