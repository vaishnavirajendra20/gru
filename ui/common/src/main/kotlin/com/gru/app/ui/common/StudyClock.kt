package com.gru.app.ui.common

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val MILLIS = 1000L

// Written each minute while studying, so that little is lost if the app is closed suddenly.
private const val KEEP_EVERY_MS = 60_000L

/**
 * Times study: the time during which at least one study screen is in front, however many are. Called from the main
 * thread only. [keep] is given whole seconds and must return at once.
 */
class StudyClock(
    private val now: () -> Long = SystemClock::elapsedRealtime,
    private val keep: (seconds: Long) -> Unit,
) {
    private var screens = 0
    private var since = 0L

    fun enter() {
        if (screens++ == 0) since = now()
    }

    fun leave() {
        if (screens == 0) return
        tick()
        screens--
    }

    /** Keeps the whole seconds counted so far; what is left over is counted later. */
    fun tick() {
        if (screens == 0) return
        val seconds = (now() - since) / MILLIS
        if (seconds > 0) {
            keep(seconds)
            since += seconds * MILLIS
        }
    }
}

/** Null where time is not counted, as in a test of one screen. */
val LocalStudyClock = staticCompositionLocalOf<StudyClock?> { null }

/** Put on a screen where studying happens: reading, writing notes or taking a test. */
@Composable
fun CountsAsStudy() {
    val clock = LocalStudyClock.current ?: return
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(clock) {
        clock.enter()
        val keeping =
            scope.launch {
                while (isActive) {
                    delay(KEEP_EVERY_MS)
                    clock.tick()
                }
            }
        onPauseOrDispose {
            keeping.cancel()
            clock.leave()
        }
    }
}
