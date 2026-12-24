package com.gru.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class FullDiskTest {
    private val full = RuntimeException("Error code: 13, message: database or disk is full")

    @Test
    fun onlyAFullDiskIsSurvived() {
        assertTrue(survivable(full, onMainThread = false))
        assertTrue(survivable(IllegalStateException("save failed", full), onMainThread = false))
        assertFalse(survivable(RuntimeException("no such table"), onMainThread = false))
        assertFalse(survivable(full, onMainThread = true))
    }

    /** Coroutines must go on marking their failures, or a full disk would close the app again. */
    @Test
    fun aFailureFromACoroutineIsKnownForOne() {
        val seen = AtomicReference<Throwable>()
        val arrived = CountDownLatch(1)
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, error ->
            seen.set(error)
            arrived.countDown()
        }
        try {
            CoroutineScope(Dispatchers.Default).launch { throw IllegalStateException(full.message) }
            assertTrue(arrived.await(5, TimeUnit.SECONDS))
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before)
        }
        assertTrue(survivable(seen.get(), onMainThread = true))
    }
}
