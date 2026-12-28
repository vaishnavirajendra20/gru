package com.gru.app.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.database.StudyTimeStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

private const val KEEP_MS = 5_000L

@HiltViewModel
class StudyTimeViewModel
    @Inject
    constructor(
        private val store: StudyTimeStore,
    ) : ViewModel() {
        /** Null until read, and if it cannot be read; the rest of Home does not wait for it. */
        val week: StateFlow<StudyWeek?> =
            combine(store.days(), store.goal()) { days, goal -> studyWeek(days, LocalDate.now().toEpochDay(), goal) }
                .catch<StudyWeek?> { emit(null) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MS), null)

        /** Null hands the goal back to the app. */
        fun setGoal(minutes: Int?) {
            viewModelScope.launch { runCatching { store.setGoal(minutes?.coerceIn(OWN_GOAL_LEAST, OWN_GOAL_MOST)) } }
        }
    }
