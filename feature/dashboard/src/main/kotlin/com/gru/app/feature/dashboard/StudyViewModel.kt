package com.gru.app.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.learning.Learning
import com.gru.app.core.learning.TestScore
import com.gru.app.core.learning.recommendations
import com.gru.app.core.learning.testScores
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What Home puts forward from the learning record (T10.10.3). */
data class StudyNow(
    val topics: List<String> = emptyList(),
    val goals: List<String> = emptyList(),
    /** The latest marked tests, newest first. */
    val tests: List<TestScore> = emptyList(),
)

@HiltViewModel
class StudyViewModel
    @Inject
    constructor(
        private val learning: Learning,
    ) : ViewModel() {
        private val mutable = MutableStateFlow(StudyNow())
        val state: StateFlow<StudyNow> = mutable.asStateFlow()

        /** Reads what is kept; it does not go through the files again, so Home stays quick. */
        fun load() {
            viewModelScope.launch(Dispatchers.Default) {
                val topics = learning.recommendations(System.currentTimeMillis()).take(MOST).map { it.topic.concept.name }
                val goals = learning.store.goals().map { it.title }
                val tests = learning.testScores().filter { it.outOf > 0 }.sortedByDescending { it.at }
                mutable.value = StudyNow(topics, goals.take(MOST), tests.take(MOST))
            }
        }

        private companion object {
            const val MOST = 3
        }
    }
