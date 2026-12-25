package com.gru.app.core.assessment

import com.gru.app.core.model.Mistake
import com.gru.app.core.model.MistakeKind
import com.gru.app.core.model.PointResult
import com.gru.app.core.model.Question

/**
 * What to read about an answer (plan 5.7.4): what was wrong or missing first, with the student's own words and the
 * file's, then what was right, then the next step. Marks are shown apart, so that they can be hidden.
 */
internal fun feedback(
    question: Question,
    points: List<PointResult>,
    mistakes: List<Mistake>,
    needsReview: Boolean,
): String =
    buildString {
        if (needsReview) appendLine("I am not sure about this marking. Please check it against the answer below.")
        mistakes.filter { it.kind != MistakeKind.NOT_ANSWERED }.forEach {
            appendLine(if (it.evidence.isEmpty()) it.note else "You wrote \"${it.evidence}\". ${it.note}")
        }
        if (mistakes.any { it.kind == MistakeKind.NOT_ANSWERED }) appendLine("You did not answer this one.")
        val right = points.filter { it.marks > 0 }
        right.forEach { appendLine("Right: ${it.point}") }
        val source = question.sources.firstOrNull()
        if (mistakes.isEmpty()) {
            appendLine("Next: try using this in a new example of your own.")
        } else if (source != null) {
            appendLine("${source.title}, page ${source.page}: \"${source.quote}\"")
            appendLine("Next: read that page, then answer this again without looking.")
        }
    }.trim()
