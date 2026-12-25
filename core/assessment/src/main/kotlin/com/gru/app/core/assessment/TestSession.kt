package com.gru.app.core.assessment

import com.gru.app.core.model.IntegrityEvent
import com.gru.app.core.model.IntegrityFlag
import com.gru.app.core.model.Question
import com.gru.app.core.model.TestAnswer
import com.gru.app.core.model.TestAttempt
import com.gru.app.core.model.TestMode
import com.gru.app.core.model.TestPaper

/** How an answer reached the app. Recognised kinds are only saved once the student has confirmed what was read. */
enum class InputMethod(
    val recognised: Boolean,
) {
    TYPED(false),
    CHOICE(false),
    HANDWRITING(true),
    VOICE(true),
}

/** One change to an answer, from any way of entering it (T7.7.2). Handwriting and voice arrive with Stages 8 and 9. */
data class AnswerInput(
    val method: InputMethod,
    val text: String = "",
    val choice: Int? = null,
    val confirmed: Boolean = !method.recognised,
)

/** What the student may be helped with while answering, by mode (T7.7.3). */
data class Assistance(
    val reveal: Boolean,
    val timed: Boolean,
    /** Screenshots and recording are blocked and what looks like outside help is noted. */
    val watched: Boolean,
)

val TestMode.assistance: Assistance
    get() =
        when (this) {
            TestMode.LEARN -> Assistance(reveal = true, timed = false, watched = false)
            TestMode.PRACTICE -> Assistance(reveal = true, timed = true, watched = false)
            TestMode.EXAM, TestMode.PAST_PAPER -> Assistance(reveal = false, timed = true, watched = true)
        }

/** Text that arrives all at once and is this long was not typed. */
private const val PASTE = 80
private const val MILLIS_PER_MINUTE = 60_000L

/** The state of one attempt. Every change returns a new session, so that what is saved is what is shown. */
data class TestSession(
    val paper: TestPaper,
    val attempt: TestAttempt,
    val shownAt: Long = attempt.startedAt,
) {
    private val mode get() = paper.config.mode
    val assistance get() = mode.assistance
    val submitted get() = attempt.submittedAt != null

    fun answer(questionId: String) = attempt.answers.firstOrNull { it.questionId == questionId } ?: TestAnswer(questionId)

    /** Null when the test is not timed. */
    fun millisLeft(now: Long): Long? {
        val minutes = paper.config.minutes?.takeIf { assistance.timed } ?: return null
        return (attempt.startedAt + minutes * MILLIS_PER_MINUTE - now).coerceAtLeast(0)
    }

    private fun changed(answer: TestAnswer) =
        copy(attempt = attempt.copy(answers = attempt.answers.filterNot { it.questionId == answer.questionId } + answer))

    /** Takes [input] as the answer. Nothing changes after submission, or for recognised text not yet confirmed. */
    fun enter(
        question: Question,
        input: AnswerInput,
        now: Long,
    ): TestSession {
        if (submitted || !input.confirmed) return this
        val before = answer(question.id)
        val pasted = input.method == InputMethod.TYPED && input.text.length - before.text.length >= PASTE
        val next =
            when (input.method) {
                InputMethod.CHOICE -> before.copy(choice = input.choice)
                else -> before.copy(text = input.text)
            }
        val timed = next.copy(millis = before.millis + (now - shownAt).coerceAtLeast(0))
        val after = changed(timed).copy(shownAt = now)
        return if (pasted) after.note(IntegrityEvent.LARGE_PASTE, now) else after
    }

    /** The student moved to another question, so time starts counting for it. */
    fun showing(now: Long) = copy(shownAt = now)

    /** Looking at the key. Refused where the mode does not allow it, and noted that it was asked for. */
    fun reveal(
        questionId: String,
        now: Long,
    ): TestSession =
        if (submitted) {
            this
        } else if (assistance.reveal) {
            changed(answer(questionId).copy(revealed = true, helpUsed = true))
        } else {
            note(IntegrityEvent.HELP_ASKED, now)
        }

    fun mayShowKey(questionId: String) = submitted || answer(questionId).revealed

    /** Kept only where the attempt is watched, and only while it is open. The same thing twice in a row is one. */
    fun note(
        event: IntegrityEvent,
        now: Long,
    ): TestSession {
        val repeat = attempt.flags.lastOrNull()?.let { it.event == event && now - it.at < MILLIS_PER_MINUTE / 2 } == true
        if (submitted || !assistance.watched || repeat) return this
        return copy(attempt = attempt.copy(flags = attempt.flags + IntegrityFlag(event, now)))
    }

    fun submit(now: Long) = if (submitted) this else copy(attempt = attempt.copy(submittedAt = now))
}
