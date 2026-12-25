package com.gru.app.core.teaching

import com.gru.app.core.memory.LearningMemory
import com.gru.app.core.memory.Need
import com.gru.app.core.memory.PreferenceExtractor
import com.gru.app.core.memory.Recall
import com.gru.app.core.model.MemoryCategory
import com.gru.app.core.retrieval.GroundedResult

/** A request with what is remembered worked into it, or [reply] when there was nothing to do but remember. */
internal data class Prepared(
    val context: ActionContext,
    val reply: GroundedResult? = null,
)

/** Takes what the message says to remember, then brings in what bears on the request (plan T5.9.4). */
internal suspend fun LearningMemory.prepare(context: ActionContext): Prepared {
    val request = context.request
    val heard = request.question?.let(PreferenceExtractor::hear)
    heard?.candidates?.forEach { remember(it) }
    if (heard?.onlyThat == true) {
        val what =
            heard.candidates.map {
                if (it.category == MemoryCategory.PREFERENCE) "you prefer ${it.value}" else it.value
            }
        return Prepared(context, GroundedResult.Remembered(what))
    }
    val task = TaskClassifier.classify(request.action, request.question)
    val recall = recall(need(task), request.source.documentId)
    return Prepared(context.with(recall))
}

private fun need(task: TaskType) =
    when {
        task == TaskType.FACTUAL -> Need.LOOK_UP
        task.solvable || task == TaskType.MISCONCEPTION -> Need.PROBLEM
        task == TaskType.CONCEPT -> Need.EXPLANATION
        else -> Need.PLANNING
    }

/** What the student chose on screen wins over what is remembered. */
private fun ActionContext.with(recall: Recall): ActionContext {
    val level = recall.level?.takeIf { !signals.levelChosen }
    val hintMode = recall.hintsFirst == true && mode == TeachingMode.DEFAULT
    return copy(
        request = if (hintMode) request.copy(teachingMode = TeachingMode.LEARN_WITH_ME.id) else request,
        signals = signals.copy(level = level ?: signals.level, repeatedError = recall.repeatedMistake),
        memory = recall.lines,
    )
}

/** Says on the answer what of the student's own was used, under "Why this answer?". */
internal fun GroundedResult.using(lines: List<String>): GroundedResult {
    if (lines.isEmpty()) return this
    val used = "Gru remembered: ${lines.joinToString("; ")}."
    return when (this) {
        is GroundedResult.Answered -> copy(why = "$why $used".trim())
        is GroundedResult.Guided -> copy(why = listOfNotNull(why, used).joinToString(" "))
        else -> this
    }
}
