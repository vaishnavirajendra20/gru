package com.gru.app.core.handwriting

import com.gru.app.core.model.ReadLine
import com.gru.app.core.model.Reading
import com.gru.app.core.model.ReadingKind
import com.gru.app.core.model.TypedMaths

private val STEP_NUMBER = Regex("^Line \\d+")
private val WORDS = Regex("[A-Za-z]{4,}")

/** A problem the checker knows what to do with: an equation written on its own is one to solve. */
fun asProblem(line: String): String = if ('=' in line && !WORDS.containsMatchIn(line.replace("sqrt", ""))) "Solve $line" else line

/** The checker counts steps; the student counts the lines they wrote. [line] is counted from 0. */
fun asWritten(
    why: String,
    line: Int,
): String = why.replace(STEP_NUMBER, "Line ${line + 1}")

/**
 * A confirmed reading as the steps of a solution (plan T8.9.1). [lineOf] says which line of the reading each step is;
 * [skipped] are lines that could not be put as something to check, so nothing is claimed about them.
 */
data class Working(
    val steps: List<String>,
    val lineOf: List<Int>,
    val skipped: List<Int>,
) {
    /** The line a checker's complaint about [step] is on; null when it is about no step here. */
    fun line(step: String): Int? = steps.indexOf(step.trim()).takeIf { it >= 0 }?.let(lineOf::get)
}

/** How [line] would be typed; null when it cannot be. */
fun typed(
    line: ReadLine,
    kind: ReadingKind,
): String? = (if (kind == ReadingKind.MATHS) TypedMaths.write(line.text) else line.text.trim())?.takeIf { it.isNotEmpty() }

/** The working in [reading]. [problem] is the line that states the problem, when the page holds it; it is no step. */
fun working(
    reading: Reading,
    problem: Int? = null,
): Working {
    val lines = reading.lines.indices.filter { it != problem }
    val written = lines.associateWith { typed(reading.lines[it], reading.kind) }
    val kept = lines.filter { written[it] != null }
    return Working(kept.map { written.getValue(it).orEmpty() }, kept, lines - kept.toSet())
}
