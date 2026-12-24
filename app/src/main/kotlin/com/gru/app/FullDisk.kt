package com.gru.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast

// SQLite's own words for result code 13, in every driver.
private const val FULL = "database or disk is full"

// What coroutines attach to a failure they hand to the thread. Kept by name in proguard-rules.pro.
private const val FROM_COROUTINE = "DiagnosticCoroutineContextException"

/**
 * A save that fails because the disk is full must not close the app (plan T4.10.3): the write is rolled back, what
 * was there stays, and the student is told. Anything else still goes where it went before.
 */
fun guardAgainstFullDisk(context: Context) {
    val before = Thread.getDefaultUncaughtExceptionHandler()
    val main = Handler(Looper.getMainLooper())
    Thread.setDefaultUncaughtExceptionHandler { thread, error ->
        if (survivable(error, thread === Looper.getMainLooper().thread)) {
            main.post { Toast.makeText(context, R.string.storage_full, Toast.LENGTH_LONG).show() }
        } else {
            before?.uncaughtException(thread, error)
        }
    }
}

/**
 * Whether the app can carry on after [error]: only a full disk, and on the main thread only one that came out of a
 * coroutine, since anything else thrown there has already stopped the screen's loop.
 */
internal fun survivable(
    error: Throwable,
    onMainThread: Boolean,
): Boolean {
    val full = generateSequence(error) { it.cause }.any { it.message.orEmpty().contains(FULL) }
    return full && (!onMainThread || error.suppressed.any { it.javaClass.simpleName == FROM_COROUTINE })
}
