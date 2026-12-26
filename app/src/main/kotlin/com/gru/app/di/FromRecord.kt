package com.gru.app.di

import com.gru.app.core.database.OutcomeStore
import com.gru.app.core.learning.Learning
import com.gru.app.core.learning.personal
import com.gru.app.core.teaching.ActionContext
import com.gru.app.core.teaching.TaskClassifier
import com.gru.app.core.teaching.TaskType

/**
 * Works the learning record into a request (T10.9). What the student chose or said wins over what was worked out, and
 * a look-up of a fact is left as it is.
 */
internal suspend fun fromRecord(
    learning: Learning,
    outcomes: OutcomeStore,
    context: ActionContext,
): ActionContext {
    val request = context.request
    if (TaskClassifier.classify(request.action, request.question) == TaskType.FACTUAL) return context
    val words = listOfNotNull(request.question, request.tried, request.text).joinToString("\n")
    val personal = learning.personal(words, request.source.documentId, outcomes.all())
    val open = !context.signals.levelChosen && context.signals.level == null && request.depth == null
    val level = personal.level.takeIf { open }
    val because = if (level == null && !personal.repeatedError) emptyList() else personal.because
    return context.copy(
        signals =
            context.signals.copy(
                level = level ?: context.signals.level,
                repeatedError = context.signals.repeatedError || personal.repeatedError,
            ),
        memory = context.memory + because,
    )
}
