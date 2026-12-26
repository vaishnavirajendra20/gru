package com.gru.app.core.teaching

import com.gru.app.core.memory.LearningMemory
import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.model.SafetyKind
import com.gru.app.core.model.StrategyOutcome
import com.gru.app.core.model.StudyAction
import com.gru.app.core.retrieval.GroundedResult
import com.gru.app.core.safety.SafetyCheck
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

/** Everything one action is carried out with (plan T5.1.2). [memory] is what was recalled about the student for it. */
data class ActionContext(
    val request: ActionRequest,
    /** The files the answer may be taken from. */
    val scope: RetrievalScope,
    val memory: List<String> = emptyList(),
    val signals: Signals = Signals(),
    /** The last few exchanges of this session, for follow-up questions (plan T5.7.1). */
    val recent: List<Exchange> = emptyList(),
) {
    val mode get() = TeachingMode.of(request.teachingMode)
}

/** What comes of an action, in order; a flow ends with [Done] or [NotAvailable]. */
sealed interface ActionEvent {
    /** A task done in steps has finished [done] of [of]. */
    data class Progress(
        val done: Int,
        val of: Int,
    ) : ActionEvent

    /** [followUps] are actions worth offering next on the same words. */
    data class Done(
        val result: GroundedResult,
        val followUps: List<StudyAction> = emptyList(),
    ) : ActionEvent

    /** Nothing can do this yet; the model is not asked to improvise it. */
    data class NotAvailable(
        val action: StudyAction,
    ) : ActionEvent
}

fun interface ActionHandler {
    fun handle(context: ActionContext): Flow<ActionEvent>
}

/** The result of a dispatched action, for a caller that shows nothing in between. */
suspend fun ActionDispatcher.result(context: ActionContext): GroundedResult =
    when (val last = dispatch(context).last()) {
        is ActionEvent.Done -> last.result
        else -> GroundedResult.NotInFiles(byModel = false, passages = emptyList())
    }

/** What became of one request, for evaluation. It holds nothing that was read or written. */
data class ActionTrace(
    val action: StudyAction,
    val outcome: String,
    val millis: Long,
)

/**
 * The one way an AI action is carried out (plan Part 5.1). Later stages [register] their actions; this class does not
 * change for them. Cancelling the collector stops the work.
 */
class ActionDispatcher(
    private val classifier: SafetyClassifier? = null,
    private val trace: (ActionTrace) -> Unit = {},
    private val now: () -> Long = System::currentTimeMillis,
    private val observe: suspend (StrategyOutcome) -> Unit = {},
    private val memory: LearningMemory? = null,
    /** Adds what the learning record says about a request, after what is remembered (T10.9). */
    private val learned: suspend (ActionContext) -> ActionContext = { it },
) {
    private val handlers = mutableMapOf<StudyAction, ActionHandler>()

    fun register(
        handler: ActionHandler,
        vararg actions: StudyAction,
    ): ActionDispatcher {
        for (action in actions) require(handlers.put(action, handler) == null) { "$action has a handler" }
        return this
    }

    fun handles(action: StudyAction) = action in handlers

    fun dispatch(context: ActionContext): Flow<ActionEvent> {
        // Before any teaching: some messages get a built-in reply and no lesson (plan T5.2.4, T5.7.2).
        val typed = listOfNotNull(context.request.question, context.request.tried).joinToString("\n")
        val safety = SafetyCheck.classify(typed)
        if (safety != null) return flow { emit(ActionEvent.Done(GroundedResult.Safety(safety))) }
        return flow {
            if (classifier != null && classifier.doubtful(typed) && classifier.distressed(typed)) {
                emit(ActionEvent.Done(GroundedResult.Safety(SafetyKind.SUPPORT)))
            } else {
                val followed = context.copy(request = FollowUp.resolve(context.request, context.recent))
                // What is remembered and recorded belongs to a file; the student's own writing is in none.
                val remembering = memory.takeUnless { OWN_WRITING in followed.request.preferences }
                val prepared = remembering?.prepare(followed) ?: Prepared(followed)
                if (prepared.reply != null) {
                    emit(ActionEvent.Done(prepared.reply))
                } else {
                    val made = if (remembering == null) prepared.context else learned(prepared.context)
                    emitAll(carriedOut(made).map { telling(it, made) }.onEach { note(context, made, it) })
                }
            }
        }
    }

    private fun telling(
        event: ActionEvent,
        made: ActionContext,
    ) = if (event is ActionEvent.Done) event.copy(result = event.result.using(made.memory)) else event

    private suspend fun note(
        before: ActionContext,
        made: ActionContext,
        event: ActionEvent,
    ) {
        if (event !is ActionEvent.Done || OWN_WRITING in made.request.preferences) return
        val document = made.request.source.documentId
        for ((strategy, seen) in observations(before, made, event.result)) {
            observe(StrategyOutcome(strategy, seen, document, now()))
        }
    }

    private fun carriedOut(context: ActionContext): Flow<ActionEvent> {
        val action = route(context.request)
        val handler = handlers[action] ?: return flow { emit(ActionEvent.NotAvailable(action)) }
        return flow {
            val started = now()
            var outcome = "cancelled"
            try {
                handler.handle(context).onEach { outcome = name(it) }.collect { emit(it) }
            } finally {
                trace(ActionTrace(action, outcome, now() - started))
            }
        }
    }

    /** A typed request for a summary of the whole file is the broad task, not a question to search for (D-035). */
    private fun route(request: ActionRequest): StudyAction {
        val summary = request.action == StudyAction.ASK && SUMMARY.containsMatchIn(request.question.orEmpty())
        return if (summary) StudyAction.SUMMARIZE else request.action
    }

    private fun name(event: ActionEvent) =
        when (event) {
            is ActionEvent.Progress -> {
                "progress"
            }

            is ActionEvent.Done -> {
                event.result.javaClass.simpleName
                    .lowercase()
            }

            is ActionEvent.NotAvailable -> {
                "unavailable"
            }
        }

    private companion object {
        val SUMMARY =
            Regex(
                """^\s*(please\s+)?(summari[sz]e|(give me |write )?(a |an )?(summary|overview|outline) of)""" +
                    """\s+((this|the) (whole )?(document|file|pdf|book|chapter|text|lesson|notes?)|this|it)\s*[.?!]?\s*$""",
                RegexOption.IGNORE_CASE,
            )
    }
}
