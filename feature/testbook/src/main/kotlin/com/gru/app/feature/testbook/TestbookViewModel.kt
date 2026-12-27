package com.gru.app.feature.testbook

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.assessment.Grader
import com.gru.app.core.assessment.ModelJudge
import com.gru.app.core.assessment.TestbookBackup
import com.gru.app.core.assessment.adjusted
import com.gru.app.core.assessment.memoriesOf
import com.gru.app.core.database.MemoryStore
import com.gru.app.core.database.TestStore
import com.gru.app.core.database.restore
import com.gru.app.core.learning.Learning
import com.gru.app.core.memory.LearningMemory
import com.gru.app.core.model.MistakeKind
import com.gru.app.core.model.TestAnswer
import com.gru.app.core.model.TestAttempt
import com.gru.app.core.model.TestConfig
import com.gru.app.core.model.TestPaper
import com.gru.app.core.reliability.StructuredGenerator
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** A saved test with what has been done in it. */
data class Entry(
    val test: TestPaper,
    val attempts: List<TestAttempt>,
) {
    val marked get() = attempts.filter { it.submittedAt != null }
    val mistakes: Set<MistakeKind> get() =
        marked
            .flatMap { it.evaluations }
            .flatMap { it.mistakes }
            .map { it.kind }
            .toSet()
}

/** Where the student is inside the Testbook. */
sealed interface Place {
    data object Shelf : Place

    data object Setup : Place

    data class Making(
        val done: Int,
        val of: Int,
    ) : Place

    data class Taking(
        val testId: String,
    ) : Place

    data class Marking(
        val done: Int,
        val of: Int,
    ) : Place

    data class Result(
        val testId: String,
        val attemptId: String,
    ) : Place
}

enum class Notice { NOTHING_TO_ASK, BACKUP_SAVED, BACKUP_LOADED, BACKUP_FAILED, NOTHING_TO_PRACTISE }

data class Testbook(
    val entries: List<Entry> = emptyList(),
    val place: Place = Place.Shelf,
    val filter: MistakeKind? = null,
    val notice: Notice? = null,
) {
    val shown get() = entries.filter { filter == null || filter in it.mistakes }
}

@HiltViewModel
class TestbookViewModel
    @Inject
    constructor(
        private val tests: TestStore,
        private val factory: TestFactory,
        private val generator: StructuredGenerator,
        private val memories: MemoryStore,
        private val learning: Learning,
        @ApplicationContext private val context: Context,
    ) : ViewModel() {
        private val state = MutableStateFlow(Testbook())
        val book: StateFlow<Testbook> = state.asStateFlow()
        private var work: Job? = null

        init {
            viewModelScope.launch { load() }
        }

        private suspend fun load() {
            val entries = tests.tests().map { Entry(it, tests.attempts(it.id)) }
            state.update { it.copy(entries = entries) }
        }

        fun go(place: Place) {
            work?.cancel()
            state.update { it.copy(place = place, notice = null) }
            viewModelScope.launch { load() }
        }

        fun filter(kind: MistakeKind?) = state.update { it.copy(filter = kind) }

        fun make(config: TestConfig) {
            state.update { it.copy(place = Place.Making(0, config.questionCount), notice = null) }
            work =
                viewModelScope.launch {
                    val made = factory.make(config) { done -> state.update { it.copy(place = Place.Making(done, config.questionCount)) } }
                    load()
                    state.update {
                        if (made == null) {
                            it.copy(place = Place.Setup, notice = Notice.NOTHING_TO_ASK)
                        } else {
                            it.copy(place = Place.Taking(made.id))
                        }
                    }
                }
        }

        /** A short test on what the learning record says needs it (T10.7). */
        fun practise() {
            // A double tap must not make two tests.
            if (work?.isActive == true) return
            work =
                viewModelScope.launch {
                    val plan = withContext(Dispatchers.Default) { learning.practice(System.currentTimeMillis()) }
                    if (plan == null) {
                        state.update { it.copy(notice = Notice.NOTHING_TO_PRACTISE) }
                    } else {
                        make(plan.config)
                    }
                }
        }

        /** A new test on the same choice, a level up or down when the last results call for it. */
        fun another(entry: Entry) {
            // A double tap must not make two tests.
            if (work?.isActive == true) return
            val scores = entry.marked.mapNotNull { attempt -> attempt.outOf.takeIf { it > 0 }?.let { attempt.marks.toDouble() / it } }
            make(entry.test.config.adjusted(scores))
        }

        /** Marks every answer of the submitted attempt that has not been marked yet. */
        fun mark(
            testId: String,
            attemptId: String,
        ) {
            work =
                viewModelScope.launch {
                    val test = tests.test(testId) ?: return@launch
                    val attempt = tests.attempt(attemptId) ?: return@launch
                    val grader = Grader(ModelJudge(generator))
                    val marked = attempt.evaluations.map { it.questionId }.toSet()
                    val left = test.questions.filterNot { it.id in marked }
                    left.forEachIndexed { index, question ->
                        state.update { it.copy(place = Place.Marking(index, left.size)) }
                        val answer = attempt.answers.firstOrNull { it.questionId == question.id } ?: TestAnswer(question.id)
                        tests.saveEvaluation(attemptId, grader.grade(question, answer))
                    }
                    if (left.isNotEmpty()) {
                        remember(test, attemptId)
                        withContext(Dispatchers.Default) { learning.refresh() }
                    }
                    load()
                    state.update { it.copy(place = Place.Result(testId, attemptId)) }
                }
        }

        private suspend fun remember(
            test: TestPaper,
            attemptId: String,
        ) {
            val attempt = tests.attempt(attemptId) ?: return
            val memory = LearningMemory(memories)
            memoriesOf(test, attempt).forEach { memory.remember(it) }
        }

        fun delete(testId: String) {
            viewModelScope.launch {
                tests.deleteTest(testId)
                load()
            }
        }

        fun export(to: Uri) {
            viewModelScope.launch {
                val text = TestbookBackup.write(state.value.entries.map { it.test to it.attempts })
                val saved =
                    withContext(Dispatchers.IO) {
                        runCatching {
                            checkNotNull(context.contentResolver.openOutputStream(to, "wt")).use { it.write(text.toByteArray()) }
                        }.isSuccess
                    }
                state.update { it.copy(notice = if (saved) Notice.BACKUP_SAVED else Notice.BACKUP_FAILED) }
            }
        }

        /** Adds the tests of a backup that are not here already; nothing already saved is changed. */
        fun restore(from: Uri) {
            viewModelScope.launch {
                val text =
                    withContext(Dispatchers.IO) {
                        runCatching { context.contentResolver.openInputStream(from)?.use { it.readBytes().decodeToString() } }.getOrNull()
                    }
                val found = text?.let(TestbookBackup::read)
                found?.forEach { (test, attempts) ->
                    if (tests.test(test.id) == null) tests.restore(test, attempts)
                }
                load()
                state.update { it.copy(notice = if (found == null) Notice.BACKUP_FAILED else Notice.BACKUP_LOADED) }
            }
        }
    }
