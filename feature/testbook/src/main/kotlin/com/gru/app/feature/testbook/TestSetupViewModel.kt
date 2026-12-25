package com.gru.app.feature.testbook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.assessment.Preset
import com.gru.app.core.assessment.RequestProblem
import com.gru.app.core.assessment.evidence
import com.gru.app.core.assessment.problems
import com.gru.app.core.database.ChunkContext
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.Level
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.TestConfig
import com.gru.app.core.model.TestMode
import com.gru.app.core.model.TestSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** How many of the chosen part's headings the questions will reach. */
data class Coverage(
    val covered: Int,
    val parts: Int,
)

data class Setup(
    val documents: List<Document> = emptyList(),
    val chosen: Set<String> = emptySet(),
    val firstPage: String = "",
    val lastPage: String = "",
    val count: Int = Preset.QUICK_QUIZ.count,
    val types: Set<QuestionType> = Preset.QUICK_QUIZ.types,
    val mode: TestMode = Preset.QUICK_QUIZ.mode,
    val from: Level = Preset.QUICK_QUIZ.from,
    val to: Level = Preset.QUICK_QUIZ.to,
    val minutes: String = "",
    val paperId: String? = null,
    val schemeId: String? = null,
    val coverage: Coverage? = null,
) {
    /** The request as it stands. Pages apply when one file is chosen. */
    val config: TestConfig
        get() {
            val single = chosen.size == 1
            val sources =
                chosen.sorted().map {
                    TestSource(it, firstPage.toIntOrNull().takeIf { single }, lastPage.toIntOrNull().takeIf { single })
                }
            return TestConfig(
                sources = if (mode == TestMode.PAST_PAPER) emptyList() else sources,
                questionCount = count,
                types = types,
                mode = mode,
                from = from,
                to = to,
                minutes = minutes.toIntOrNull(),
                paperId = paperId.takeIf { mode == TestMode.PAST_PAPER },
                schemeId = schemeId.takeIf { mode == TestMode.PAST_PAPER },
            )
        }

    val problems: List<RequestProblem> get() = config.problems()
}

@HiltViewModel
class TestSetupViewModel
    @Inject
    constructor(
        private val documents: DocumentStore,
        private val passages: ChunkContext,
    ) : ViewModel() {
        private val state = MutableStateFlow(Setup())
        val setup: StateFlow<Setup> = state.asStateFlow()

        init {
            refresh()
        }

        fun refresh() {
            viewModelScope.launch {
                val ready = documents.documents().filter { it.state == DocumentState.READY }
                state.update { it.copy(documents = ready, chosen = it.chosen.filter { id -> ready.any { d -> d.id == id } }.toSet()) }
            }
        }

        fun change(edit: (Setup) -> Setup) {
            val before = state.value.config
            state.update(edit)
            val config = state.value.config
            if (config != before) cover(config)
        }

        fun use(preset: Preset) =
            change {
                it.copy(
                    count = preset.count,
                    types = preset.types,
                    mode = preset.mode,
                    from = preset.from,
                    to = preset.to,
                    minutes = preset.minutes?.toString().orEmpty(),
                )
            }

        private fun cover(config: TestConfig) {
            viewModelScope.launch {
                val plan = evidence(config) { filter, limit -> passages.passages(filter, limit) }
                // Only if nothing changed while it was being read.
                state.update {
                    if (it.config == config) it.copy(coverage = Coverage(plan.covered, plan.parts).takeIf { plan.parts > 0 }) else it
                }
            }
        }
    }
