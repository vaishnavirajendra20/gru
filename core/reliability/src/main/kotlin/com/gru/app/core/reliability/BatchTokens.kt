package com.gru.app.core.reliability

import com.gru.app.core.model.GenerationEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Joins tokens that arrive within [intervalMs] of each other, so a screen redraws at most once per interval however
 * fast the model is. Order is kept, nothing is dropped, and a slow collector still slows the model down.
 */
fun Flow<GenerationEvent>.batchTokens(intervalMs: Long): Flow<GenerationEvent> =
    channelFlow {
        val lock = Mutex()
        val pending = StringBuilder()
        var timer: Job? = null

        suspend fun flush() =
            lock.withLock {
                if (pending.isNotEmpty()) {
                    send(GenerationEvent.Token(pending.toString()))
                    pending.clear()
                }
            }

        collect { event ->
            if (event is GenerationEvent.Token) {
                lock.withLock { pending.append(event.text) }
                if (timer?.isActive != true) {
                    timer =
                        launch {
                            delay(intervalMs)
                            flush()
                        }
                }
            } else {
                timer?.cancel()
                flush()
                send(event)
            }
        }
        timer?.cancel()
        flush()
    }
