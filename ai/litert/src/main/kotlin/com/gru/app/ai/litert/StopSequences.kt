package com.gru.app.ai.litert

/**
 * Cuts streamed text at the first stop sequence. The runtime has no stop option, so text that could be the start of a
 * stop sequence is held back until the next piece shows whether it is one.
 */
internal class StopSequences(
    stops: List<String>,
) {
    private val stops = stops.filter { it.isNotEmpty() }
    private val held = StringBuilder()

    var stopped = false
        private set

    /** Returns the text that is safe to show now. */
    fun accept(piece: String): String {
        if (stopped) return ""
        held.append(piece)
        val cut = stops.map { held.indexOf(it) }.filter { it >= 0 }.minOrNull()
        if (cut != null) {
            stopped = true
            return take(cut)
        }
        return take(held.length - partialStopLength())
    }

    /** The held-back text, once the stream has ended without a stop sequence. */
    fun flush(): String = if (stopped) "" else take(held.length)

    private fun take(length: Int): String {
        val out = held.substring(0, length)
        held.delete(0, length)
        return out
    }

    private fun partialStopLength(): Int =
        stops.maxOfOrNull { stop ->
            (minOf(stop.length - 1, held.length) downTo 1).firstOrNull { held.endsWith(stop.substring(0, it)) } ?: 0
        } ?: 0
}
