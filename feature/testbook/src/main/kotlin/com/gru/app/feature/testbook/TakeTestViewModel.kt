package com.gru.app.feature.testbook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.assessment.AnswerInput
import com.gru.app.core.assessment.TestSession
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.TestStore
import com.gru.app.core.model.IntegrityEvent
import com.gru.app.core.model.Question
import com.gru.app.core.model.TestAttempt
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

private const val TICK = 1000L

/** One attempt at a saved test. Each change is saved as it is made, so that nothing is lost if the app goes. */
@HiltViewModel
class TakeTestViewModel
    @Inject
    constructor(
        private val tests: TestStore,
        private val ids: IdGenerator,
    ) : ViewModel() {
        private val state = MutableStateFlow<TestSession?>(null)
        val session: StateFlow<TestSession?> = state.asStateFlow()

        private val left = MutableStateFlow<Long?>(null)
        val millisLeft: StateFlow<Long?> = left.asStateFlow()

        private val writing = Mutex()
        private var clock: Job? = null

        internal var now: () -> Long = System::currentTimeMillis

        /** Opens the unfinished attempt at [testId] when there is one, otherwise starts a new one. */
        fun open(testId: String) {
            if (state.value?.paper?.id == testId && state.value?.submitted == false) return
            viewModelScope.launch {
                val paper = tests.test(testId) ?: return@launch
                val open = tests.attempts(testId).lastOrNull { it.submittedAt == null }
                val attempt = open ?: TestAttempt(ids.newId(), testId, now()).also { tests.save(it) }
                state.value = TestSession(paper, attempt).showing(now())
                tick()
            }
        }

        private fun tick() {
            clock?.cancel()
            clock =
                viewModelScope.launch {
                    var remaining = timeLeft()
                    while (remaining != null && remaining > 0) {
                        delay(TICK)
                        remaining = timeLeft()
                    }
                    if (remaining == 0L) submit()
                }
        }

        /** Null when there is no open timed attempt. */
        private fun timeLeft(): Long? {
            val remaining = state.value?.takeUnless { it.submitted }?.millisLeft(now())
            left.value = remaining
            return remaining
        }

        private fun change(edit: (TestSession) -> TestSession) {
            val before = state.value ?: return
            val after = edit(before)
            state.value = after
            viewModelScope.launch { save(before, after) }
        }

        private suspend fun save(
            before: TestSession,
            after: TestSession,
        ) = writing.withLock {
            after.attempt.answers
                .filterNot { it in before.attempt.answers }
                .forEach { tests.saveAnswer(after.attempt.id, it) }
            if (after.attempt.flags != before.attempt.flags || after.attempt.submittedAt != before.attempt.submittedAt) {
                tests.save(after.attempt)
            }
        }

        fun enter(
            question: Question,
            input: AnswerInput,
        ) = change { it.enter(question, input, now()) }

        fun showing() = change { it.showing(now()) }

        fun reveal(questionId: String) = change { it.reveal(questionId, now()) }

        fun note(event: IntegrityEvent) = change { it.note(event, now()) }

        fun submit() = change { it.submit(now()) }
    }
