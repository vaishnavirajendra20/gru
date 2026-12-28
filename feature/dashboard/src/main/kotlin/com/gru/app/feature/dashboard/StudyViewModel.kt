package com.gru.app.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.database.NotebookStore
import com.gru.app.core.learning.Learning
import com.gru.app.core.learning.MasteryState
import com.gru.app.core.learning.Reason
import com.gru.app.core.learning.TestScore
import com.gru.app.core.learning.daysTo
import com.gru.app.core.learning.recommendations
import com.gru.app.core.learning.testScores
import com.gru.app.core.model.LearningGoal
import com.gru.app.core.model.Notebook
import com.gru.app.core.model.OpenedNotebooks
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val MOST = 3
private const val MOST_NOTEBOOKS = 4

/** A topic to go back to: why, where it stands, and the passage it can be read in, where one is kept. */
data class RevisionTopic(
    val name: String,
    val reason: Reason?,
    val state: MasteryState,
    val documentId: String? = null,
    val quote: String = "",
)

/** A goal and, when it has an exam still to come, how many days are left. */
data class Upcoming(
    val title: String,
    val examDate: Long? = null,
    val daysLeft: Int? = null,
)

/** What Home puts forward from the learning record (T10.10.3). */
data class StudyNow(
    val topics: List<RevisionTopic> = emptyList(),
    val goals: List<Upcoming> = emptyList(),
    /** The latest marked tests, newest first. */
    val tests: List<TestScore> = emptyList(),
    val notebooks: List<Notebook> = emptyList(),
)

/** Exams still to come, the nearest first, then goals with no date; an exam that has passed is left off. */
internal fun upcomingOf(
    goals: List<LearningGoal>,
    now: Long,
): List<Upcoming> =
    goals
        .map { Upcoming(it.title, it.examDate, daysTo(it, now)) }
        .filter { it.examDate == null || it.daysLeft != null }
        .sortedBy { it.daysLeft ?: Int.MAX_VALUE }
        .take(MOST)

/** Those opened lately first, then the others as they come. */
internal fun recentNotebooks(
    all: List<Notebook>,
    opened: List<String>,
): List<Notebook> =
    all
        .sortedBy { notebook -> opened.indexOf(notebook.id).let { if (it < 0) opened.size else it } }
        .take(MOST_NOTEBOOKS)

@HiltViewModel
class StudyViewModel
    @Inject
    constructor(
        private val learning: Learning,
        private val notebooks: NotebookStore,
        private val opened: OpenedNotebooks,
    ) : ViewModel() {
        private val mutable = MutableStateFlow(StudyNow())
        val state: StateFlow<StudyNow> = mutable.asStateFlow()

        /** Reads what is kept; it does not go through the files again, so Home stays quick. */
        fun load() {
            viewModelScope.launch(Dispatchers.Default) {
                val now = System.currentTimeMillis()
                val tests = learning.testScores().filter { it.outOf > 0 }.sortedByDescending { it.at }
                mutable.value =
                    StudyNow(
                        topics(now),
                        upcomingOf(learning.store.goals(), now),
                        tests.take(MOST),
                        recentNotebooks(notebooks.notebooks().first(), opened.ids()),
                    )
            }
        }

        private suspend fun topics(now: Long): List<RevisionTopic> {
            val found = learning.recommendations(now).take(MOST)
            if (found.isEmpty()) return emptyList()
            val sources = learning.store.sources().groupBy { it.conceptId }
            return found.map { recommendation ->
                val concept = recommendation.topic.concept
                val kept = sources[concept.id].orEmpty()
                val source = kept.firstOrNull { it.documentId == concept.preferredDocumentId } ?: kept.firstOrNull()
                RevisionTopic(
                    concept.name,
                    recommendation.reasons.firstOrNull(),
                    recommendation.topic.mastery.state,
                    source?.documentId,
                    source?.quote.orEmpty(),
                )
            }
        }
    }
