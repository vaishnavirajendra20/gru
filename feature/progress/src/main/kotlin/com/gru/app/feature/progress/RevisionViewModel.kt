package com.gru.app.feature.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.learning.Cards
import com.gru.app.core.learning.ConceptGraph
import com.gru.app.core.learning.Grade
import com.gru.app.core.learning.Learning
import com.gru.app.core.learning.Profile
import com.gru.app.core.learning.Recommendation
import com.gru.app.core.learning.Recommender
import com.gru.app.core.learning.Reminders
import com.gru.app.core.learning.daysTo
import com.gru.app.core.learning.mistakeHistory
import com.gru.app.core.learning.perDay
import com.gru.app.core.learning.postponed
import com.gru.app.core.learning.reviewed
import com.gru.app.core.learning.share
import com.gru.app.core.model.Evidence
import com.gru.app.core.model.EvidenceSource
import com.gru.app.core.model.LearningGoal
import com.gru.app.core.model.RevisionItem
import com.gru.app.core.model.RevisionStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val USUAL_MINUTES = 20
private const val PUT_OFF_DAYS = 3

/** A goal with a date ahead and what getting through the cards before it takes. */
data class Countdown(
    val goal: LearningGoal,
    val days: Int,
    val perDay: Int,
)

data class RevisionState(
    val loading: Boolean = true,
    val minutes: Int = USUAL_MINUTES,
    /** What is left of this sitting; the first is on screen. */
    val queue: List<RevisionItem> = emptyList(),
    val shown: Boolean = false,
    val recommendations: List<Recommendation> = emptyList(),
    val countdowns: List<Countdown> = emptyList(),
    val dismissed: List<RevisionItem> = emptyList(),
    val reminders: Boolean = false,
)

@HiltViewModel
class RevisionViewModel
    @Inject
    constructor(
        private val learning: Learning,
        private val reminders: Reminders,
    ) : ViewModel() {
        private val mutable = MutableStateFlow(RevisionState(reminders = reminders.on))
        val state: StateFlow<RevisionState> = mutable.asStateFlow()

        init {
            change { learning.refresh() }
        }

        fun time(minutes: Int) {
            mutable.update { it.copy(minutes = minutes) }
            change {}
        }

        fun show() = mutable.update { it.copy(shown = true) }

        /** What the student says of their recall moves the date and is noted as practice, not as a checked answer. */
        fun grade(
            item: RevisionItem,
            grade: Grade,
        ) = change {
            val now = System.currentTimeMillis()
            val exam =
                learning.store
                    .goals()
                    .mapNotNull { daysTo(it, now) }
                    .minOrNull()
            learning.store.save(reviewed(item, grade, now, exam))
            if (item.conceptId.isNotEmpty()) {
                val seen =
                    Evidence(item.conceptId, EvidenceSource.CARD, "${item.id}:$now", now, item.documentId, share = grade.share)
                learning.store.addEvidence(listOf(seen))
            }
        }

        fun putOff(item: RevisionItem) = change { learning.store.save(postponed(item, PUT_OFF_DAYS, System.currentTimeMillis())) }

        fun dismiss(item: RevisionItem) = change { learning.store.save(item.copy(status = RevisionStatus.DISMISSED)) }

        fun bringBack(item: RevisionItem) = change { learning.store.save(item.copy(status = RevisionStatus.ACTIVE)) }

        fun rewrite(
            item: RevisionItem,
            front: String,
            back: String,
        ) {
            if (front.isNotBlank() && back.isNotBlank()) {
                change { learning.store.save(item.copy(front = front.trim(), back = back.trim())) }
            }
        }

        fun remind(on: Boolean) {
            reminders.set(on)
            mutable.update { it.copy(reminders = on) }
        }

        private fun change(action: suspend () -> Unit) {
            viewModelScope.launch(Dispatchers.Default) {
                action()
                val loaded = load(mutable.value.minutes)
                mutable.update { loaded.copy(minutes = it.minutes, reminders = it.reminders) }
            }
        }

        private suspend fun load(minutes: Int): RevisionState {
            val now = System.currentTimeMillis()
            val concepts = learning.store.concepts()
            val evidence = learning.store.evidence()
            val goals = learning.store.goals()
            val items = learning.store.items()
            val recommendations =
                Recommender.recommend(
                    Profile.topics(concepts, evidence, now),
                    mistakeHistory(concepts, evidence),
                    ConceptGraph(learning.store.links()),
                    goals,
                    now,
                )
            val active = items.count { it.status == RevisionStatus.ACTIVE }
            val countdowns = goals.mapNotNull { goal -> daysTo(goal, now)?.let { Countdown(goal, it, perDay(active, it)) } }
            return RevisionState(
                loading = false,
                queue = Cards.session(items, recommendations, now, minutes),
                recommendations = recommendations,
                countdowns = countdowns,
                dismissed = items.filter { it.status == RevisionStatus.DISMISSED },
            )
        }
    }
