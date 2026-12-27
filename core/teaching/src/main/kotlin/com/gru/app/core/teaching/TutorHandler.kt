package com.gru.app.core.teaching

import com.gru.app.core.database.AttemptStore
import com.gru.app.core.model.ErrorType
import com.gru.app.core.model.HelpMove
import com.gru.app.core.model.MisconceptionFinding
import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.StudentAttempt
import com.gru.app.core.model.StudyAction
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.retrieval.AnswerCitation
import com.gru.app.core.retrieval.AnswerStyle
import com.gru.app.core.retrieval.GroundedAnswerer
import com.gru.app.core.retrieval.GroundedResult
import com.gru.app.core.verification.StepChecker
import com.gru.app.core.verification.StepReport
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

private const val UNDERSTAND = 1
private const val RECALL = 2
private const val STRATEGY = 3
private const val PARTIAL = 4
private const val GUIDED = 5
private const val HINT_TRIES = 2

private val LINE_END = Regex("""\n|;|,\s*(?=then\b)|\bthen\b""")
private val BARE_NUMBER = Regex("""[-−]?\d+([.,]\d+)?( ?/ ?\d+)?""")
private val SPACE = Regex("""\s+""")

/** A sentence of the file to think about, never one that works the problem. */
private fun recall(
    hits: List<SearchHit>,
    problem: String,
): Pair<String, List<AnswerCitation>> {
    for (hit in hits) {
        val sentence = sentencesOf(hit.chunk.text).firstOrNull { !addsResults(it, problem) }
        if (sentence != null) return HintLadder.recall(sentence) to listOf(AnswerCitation("C1", hit, sentence))
    }
    return HintLadder.recall(null) to emptyList()
}

/** A question back to the student that does not itself give a result away. */
private suspend fun strategy(
    answerer: GroundedAnswerer,
    context: ActionContext,
    problem: String,
): String {
    repeat(HINT_TRIES) {
        val made = answerer.answer(problem, context.scope, style = AnswerStyle(Prompts.HINT))
        val text = (made as? GroundedResult.Answered)?.text ?: return HintLadder.STRATEGY
        if (text.endsWith("?") && !addsResults(text, problem)) return text
    }
    return HintLadder.STRATEGY
}

/**
 * Typed problems in the modes that start with hints (plan Part 5.5); everything else goes to [direct]. The model words
 * the third hint and the solution; rules decide how much of it is shown.
 */
class TutorHandler(
    private val direct: ActionHandler,
    private val answerer: GroundedAnswerer,
    private val attempts: AttemptStore,
    private val find: suspend (ActionContext, problem: String) -> List<SearchHit>,
    private val recorder: MisconceptionRecorder = MisconceptionRecorder { _, _, _ -> },
    private val now: () -> Long = System::currentTimeMillis,
    private val coaching: Coaching = Coaching(),
    calculator: Calculator = Calculator(),
    /** A written solution went against calculation; only the kind of problem is passed on (plan T6.7.2). */
    disagreed: () -> Unit = {},
) : ActionHandler {
    private val solutions = Solutions({ words, scope -> answerer.answer(words, scope) }, calculator, disagreed)

    override fun handle(context: ActionContext) =
        flow {
            val attempt = attemptFor(context)
            if (attempt == null) {
                emitAll(direct.handle(context))
            } else {
                val asked = context.request
                val show = PolicyEngine.askedOutright(asked.question)
                val move = asked.help ?: if (show) HelpMove.SHOW else HelpMove.NEXT
                val result =
                    if (move == HelpMove.CHECK) {
                        check(context, attempt)
                    } else {
                        advance(context, attempt, move == HelpMove.SHOW, "")
                    }
                emit(ActionEvent.Done(coaching.after(attempt, move, result)))
            }
        }

    /** The problem this request is about, or null when it is not one to help with in steps. */
    private suspend fun attemptFor(context: ActionContext): StudentAttempt? {
        val request = context.request
        val question =
            request.question
                .orEmpty()
                .trim()
                .replace(SPACE, " ")
        if (request.action != StudyAction.ASK || question.isEmpty()) return null
        // A notebook is not a file of the library, so nothing can be kept against it.
        val document =
            request.source.documentId
                .takeUnless { OWN_WRITING in request.preferences }
                .orEmpty()
        val solvable = TaskClassifier.classify(request.action, question).solvable
        // "Just tell me" after a hint means the problem in hand, not a new question.
        if (request.help == null && !solvable && PolicyEngine.askedOutright(question)) {
            return attempts.latest(document)?.takeUnless { it.finished }
        }
        val starts = solvable && TeachingLibrary.rules(context.mode).hintFirst
        if (request.help == null && !starts) return null
        val known = attempts.find(document, question)
        // Asking a finished problem again starts it afresh.
        return known?.takeUnless { it.finished && request.help == null } ?: StudentAttempt(document, question)
    }

    private suspend fun check(
        context: ActionContext,
        attempt: StudentAttempt,
    ): GroundedResult {
        val tried = context.request.tried.orEmpty()
        // Calculation first: where it can speak it is exact, and the model is not asked.
        return stepped(attempt, tried)
            ?: calculated(attempt, tried, WorkingCheck.check(attempt.problem, tried))
            ?: compared(context, attempt, tried)
    }

    /** The working line by line; null when this problem or these lines cannot be judged that way. */
    private suspend fun stepped(
        attempt: StudentAttempt,
        tried: String,
    ): GroundedResult? {
        val lines = tried.split(LINE_END).map(String::trim).filter(String::isNotEmpty)
        return when (val report = StepChecker().check(attempt.problem, lines)) {
            is StepReport.Wrong -> {
                val why = if (lines.size > 1) "Line ${report.index + 1} is the first that does not hold. ${report.why}" else report.why
                val finding = MisconceptionFinding(report.line, report.type, 1f, why, "What did you do to get this line?")
                calculated(attempt, tried, Verdict.Wrong(finding))
            }

            is StepReport.Right -> {
                if (report.complete) {
                    calculated(attempt, tried, Verdict.Right("calculation gives the same."))
                } else {
                    save(attempt)
                    GroundedResult.Guided("What you have written holds, checked by calculation. Carry it on to the end.", attempt.level)
                }
            }

            is StepReport.Unclear -> {
                // A number on its own is an answer, not a line of working: calculation may still judge it.
                val answer = lines.singleOrNull()?.takeIf(BARE_NUMBER::matches)
                answer?.let { named(attempt, tried, it) } ?: GroundedResult.Guided(report.ask, attempt.level)
            }

            null -> {
                null
            }
        }
    }

    /** [number] read as the value of x, which also judges one root of several. */
    private suspend fun named(
        attempt: StudentAttempt,
        tried: String,
        number: String,
    ): GroundedResult? {
        val report = StepChecker().check(attempt.problem, listOf("x = $number"))
        return when {
            report is StepReport.Right && report.complete -> {
                calculated(attempt, tried, Verdict.Right("calculation gives the same."))
            }

            // One root of several: true, but not all of it, and nothing to hold against the student.
            report is StepReport.Wrong && report.type == ErrorType.INCOMPLETE -> {
                save(attempt)
                GroundedResult.Guided("That is one answer, checked by calculation. There is another.", attempt.level)
            }

            else -> {
                calculated(attempt, tried, WorkingCheck.check(attempt.problem, number))
            }
        }
    }

    private suspend fun calculated(
        attempt: StudentAttempt,
        tried: String,
        verdict: Verdict,
    ): GroundedResult? =
        when (verdict) {
            is Verdict.Right -> {
                save(attempt.copy(finished = true))
                val text = "You wrote \u201c${tried.trim()}\u201d. That is right: ${verdict.evidence}"
                GroundedResult.Guided(text, attempt.level, practice = HintLadder.similar(attempt.problem))
            }

            is Verdict.Wrong -> {
                save(attempt.copy(failed = attempt.failed + 1))
                if (attempt.documentId.isNotEmpty()) recorder.record(attempt.documentId, verdict.finding, true)
                GroundedResult.Diagnosed(verdict.finding)
            }

            Verdict.Unknown -> {
                null
            }
        }

    /** What cannot be calculated is compared with the model's own working, and said to be so. */
    private suspend fun compared(
        context: ActionContext,
        attempt: StudentAttempt,
        tried: String,
    ): GroundedResult {
        val solved = solutions.solve(context, attempt.problem)
        val value = (solved as? GroundedResult.Answered)?.let { finalValue(attempt.problem, it.text) }
        if (value == null) {
            val text = "I cannot check this against your files. Look for the rule it uses, or ask for another hint."
            return GroundedResult.Guided(text, attempt.level)
        }
        if (!gives("x = $tried", value, attempt.problem) && !gives(tried, value, attempt.problem)) {
            val differs = "That differs from the answer worked from your files, which is not checked by calculation. "
            return advance(context, attempt.copy(failed = attempt.failed + 1), false, differs)
        }
        save(attempt.copy(finished = true))
        return GroundedResult.Guided(
            "That matches the answer worked from your files. It is not checked by calculation.",
            attempt.level,
            solved.citations,
            HintLadder.similar(attempt.problem),
        )
    }

    /** The next help, never the same words twice. */
    private suspend fun advance(
        context: ActionContext,
        attempt: StudentAttempt,
        outright: Boolean,
        lead: String,
    ): GroundedResult {
        val signals = context.signals.copy(hintLevel = attempt.level, failedAttempts = minOf(attempt.level, 1), outright = outright)
        val decision = PolicyEngine.decide(TaskType.PROBLEM_SOLVING, context.mode, attempt.problem, signals)
        var level = decision.hintLevel.coerceAtLeast(UNDERSTAND)
        while (level < FULL) {
            val (text, citations) = hint(context, attempt.problem, level)
            if (text !in attempt.hints) {
                save(attempt.copy(level = level, hints = attempt.hints + text))
                return GroundedResult.Guided(
                    lead + text,
                    level,
                    citations,
                    why = decision.reason,
                    strategy = decision.strategyId,
                )
            }
            if (context.mode == TeachingMode.EXAM_PRACTICE && level >= RECALL) {
                val text2 = "That is all the help exam practice gives before you try. Press Show the solution if you want it."
                return GroundedResult.Guided(lead + text2, attempt.level)
            }
            level++
        }
        return full(context, attempt)
    }

    private suspend fun full(
        context: ActionContext,
        attempt: StudentAttempt,
    ): GroundedResult {
        val made = solutions.whole(context, attempt.problem)
        if (made is GroundedResult.Guided) save(attempt.copy(level = FULL, finished = true))
        return made
    }

    private suspend fun hint(
        context: ActionContext,
        problem: String,
        level: Int,
    ): Pair<String, List<AnswerCitation>> =
        when (level) {
            UNDERSTAND -> {
                HintLadder.understand(problem) to emptyList()
            }

            RECALL -> {
                recall(find(context, problem), problem)
            }

            STRATEGY -> {
                strategy(answerer, context, problem) to emptyList()
            }

            else -> {
                val solved = solutions.sound(context, problem)
                val text =
                    when {
                        solved == null -> if (level == PARTIAL) HintLadder.FIRST_STEP else HintLadder.GUIDED
                        level == PARTIAL -> HintLadder.partial(problem, solved.text)
                        else -> HintLadder.guided(problem, solved.text)
                    }
                text to solved?.citations.orEmpty()
            }
        }

    private suspend fun save(attempt: StudentAttempt) {
        if (attempt.documentId.isNotEmpty()) attempts.save(attempt.copy(updatedAt = now()))
    }
}
