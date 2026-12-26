package com.gru.app.feature.progress

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.learning.ConceptGraph
import com.gru.app.core.learning.Learning
import com.gru.app.core.learning.MistakeHistory
import com.gru.app.core.learning.Overview
import com.gru.app.core.learning.Profile
import com.gru.app.core.learning.Topic
import com.gru.app.core.learning.export
import com.gru.app.core.learning.mistakeHistory
import com.gru.app.core.learning.overview
import com.gru.app.core.learning.testScores
import com.gru.app.core.model.ConceptLink
import com.gru.app.core.model.LearningGoal
import com.gru.app.core.model.LinkKind
import com.gru.app.core.model.Origin
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
    val mistakes: List<MistakeHistory> = emptyList(),
    val graph: ConceptGraph = ConceptGraph(emptyList()),
    val overview: Overview? = null,
    /** Set after an export: whether the file was written. */
    val exported: Boolean? = null,
)

@HiltViewModel
class ProgressViewModel
    @Inject
    constructor(
        private val learning: Learning,
        @ApplicationContext private val context: Context,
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

        /** The student says a link is wrong; it is kept as removed so that it does not come back. */
        fun unlink(link: ConceptLink) = change { learning.store.save(link.copy(removed = true)) }

        /** The student's own link. False when it would have a topic need itself. */
        fun addNeed(
            from: String,
            to: String,
        ): Boolean {
            if (state.value.graph.wouldLoop(from, to)) return false
            change { learning.store.save(ConceptLink(from, to, LinkKind.PREREQUISITE, Origin.STUDENT, 1f)) }
            return true
        }

        fun export(to: Uri) {
            viewModelScope.launch(Dispatchers.IO) {
                val text = learning.export()
                val written =
                    runCatching {
                        checkNotNull(context.contentResolver.openOutputStream(to, "wt")).use { it.write(text.toByteArray()) }
                    }.isSuccess
                mutable.update { it.copy(exported = written) }
            }
        }

        private fun change(action: suspend () -> Unit) {
            viewModelScope.launch(Dispatchers.Default) {
                action()
                val concepts = learning.store.concepts()
                val evidence = learning.store.evidence()
                val topics = Profile.topics(concepts, evidence, System.currentTimeMillis())
                val mistakes = mistakeHistory(concepts, evidence).filter { it.recurring }
                val graph = ConceptGraph(learning.store.links())
                val summary = overview(topics, learning.testScores())
                mutable.value = ProgressState(false, learning.store.goals(), topics, mistakes, graph, summary)
            }
        }
    }
