package com.gru.app.feature.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.learning.Learning
import com.gru.app.core.learning.Profile
import com.gru.app.core.learning.Topic
import com.gru.app.core.model.LearningGoal
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.util.UUID
import javax.inject.Inject

/** What the progress screen shows. [loading] while the record is being brought up to date. */
data class ProgressState(
    val loading: Boolean = true,
    val goals: List<LearningGoal> = emptyList(),
    val topics: List<Topic> = emptyList(),
)

@HiltViewModel
class ProgressViewModel
    @Inject
    constructor(
        private val learning: Learning,
    ) : ViewModel() {
        private val mutable = MutableStateFlow(ProgressState())
        val state: StateFlow<ProgressState> = mutable.asStateFlow()

        init {
            change { learning.refresh() }
        }

        /** False when [date] is written but is not a date; nothing is added then. */
        fun addGoal(
            title: String,
            date: String,
            important: Boolean,
        ): Boolean {
            val day = date.trim().takeIf(String::isNotEmpty)
            val at =
                try {
                    day?.let {
                        LocalDate
                            .parse(it)
                            .atStartOfDay(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
                    }
                } catch (ignored: DateTimeParseException) {
                    return false
                }
            if (title.isBlank()) return false
            val goal =
                LearningGoal(UUID.randomUUID().toString(), title.trim(), at, if (important) 1 else 0, System.currentTimeMillis())
            change { learning.store.save(goal) }
            return true
        }

        fun removeGoal(id: String) = change { learning.store.deleteGoal(id) }

        fun forgetTopic(conceptId: String) = change { learning.store.removeEvidenceOf(conceptId) }

        private fun change(action: suspend () -> Unit) {
            viewModelScope.launch(Dispatchers.Default) {
                action()
                val topics = Profile.topics(learning.store.concepts(), learning.store.evidence(), System.currentTimeMillis())
                mutable.value = ProgressState(false, learning.store.goals(), topics)
            }
        }
    }
