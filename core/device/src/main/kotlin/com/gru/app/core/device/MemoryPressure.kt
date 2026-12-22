package com.gru.app.core.device

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

enum class MemoryPressure { LOW, CRITICAL }

/** Delivers Android trim levels; [register] returns the function that unregisters. */
fun interface TrimSource {
    fun register(onTrim: (Int) -> Unit): () -> Unit
}

/** The trim levels Android may send (`ComponentCallbacks2`); several are deprecated there, so they are repeated. */
internal object TrimLevel {
    const val RUNNING_LOW = 10
    const val RUNNING_CRITICAL = 15
    const val BACKGROUND = 40
    const val MODERATE = 60
    const val COMPLETE = 80
}

fun pressureFor(level: Int): MemoryPressure? =
    when (level) {
        TrimLevel.RUNNING_CRITICAL, TrimLevel.COMPLETE -> MemoryPressure.CRITICAL
        TrimLevel.RUNNING_LOW, TrimLevel.BACKGROUND, TrimLevel.MODERATE -> MemoryPressure.LOW
        else -> null
    }

fun memoryPressureFlow(source: TrimSource): Flow<MemoryPressure> =
    callbackFlow {
        val unregister = source.register { level -> pressureFor(level)?.let { trySend(it) } }
        awaitClose { unregister() }
    }.conflate()
