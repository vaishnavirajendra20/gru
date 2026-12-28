package com.gru.app.feature.dashboard

import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.Document
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.retrieval.IndexStatus
import com.gru.app.ui.common.GruButton
import com.gru.app.ui.common.GruOutlinedButton
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.StudyCard

@Composable
fun DashboardScreen(
    actions: DashboardActions,
    viewModel: DashboardViewModel = hiltViewModel(),
    calm: Boolean = false,
    study: StudyViewModel = hiltViewModel(),
    time: StudyTimeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val now by study.state.collectAsStateWithLifecycle()
    val week by time.week.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { study.load() }
    DashboardContent(
        state,
        DashboardActions(
            actions.open,
            actions.library,
            actions.ask,
            actions.models,
            viewModel::retry,
            actions.notebooks,
            actions.progress,
            time::setGoal,
            actions.openSource,
            actions.notebook,
        ),
        calm,
        now,
        week,
        viewModel::cover,
    )
}

@Composable
fun DashboardContent(
    state: DashboardState,
    actions: DashboardActions,
    calm: Boolean = false,
    study: StudyNow = StudyNow(),
    week: StudyWeek? = null,
    cover: suspend (Document) -> Bitmap? = { null },
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (state) {
            DashboardState.Loading -> {
                Centred { CircularProgressIndicator(Modifier.testTag("loading")) }
            }

            DashboardState.Failed -> {
                Centred {
                    Text(stringResource(R.string.dashboard_failed))
                    GruButton(onClick = actions.retry) { Text(stringResource(R.string.dashboard_retry)) }
                }
            }

            is DashboardState.Content -> {
                Sections(state, actions, calm, study, week, cover)
            }
        }
    }
}

@Composable
private fun Centred(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}

/** One column on a narrow screen, two or three on a tablet. What to study comes before what is on the device. */
@Composable
private fun Sections(
    state: DashboardState.Content,
    actions: DashboardActions,
    calm: Boolean,
    study: StudyNow,
    week: StudyWeek?,
    cover: suspend (Document) -> Bitmap?,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(320.dp),
        modifier = Modifier.safeDrawingPadding().padding(horizontal = Space.medium).testTag("home"),
        contentPadding = PaddingValues(bottom = Space.large),
        horizontalArrangement = Arrangement.spacedBy(Space.medium),
        verticalArrangement = Arrangement.spacedBy(Space.medium),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { Welcome(actions) }
        item(span = { GridItemSpan(maxLineSpan) }) { ContinueCard(state.reading, state.readingFile, cover, actions) }
        // Time studied is left off the shorter Home.
        if (!calm && week != null) {
            item { TodayCard(week, actions.goal) }
            item { WeekCard(week) }
        }
        item { RevisionSection(study.topics, actions) }
        // Kept short: where the student was, and what to revise (UX spec 7).
        if (!calm) {
            item { GoalsSection(study.goals) }
            item(span = { GridItemSpan(maxLineSpan) }) { NotebooksSection(study.notebooks, actions) }
            item(span = { GridItemSpan(maxLineSpan) }) { Tests(study) }
            item(span = { GridItemSpan(maxLineSpan) }) { Behind() }
            item { RecentCard(state, actions) }
            item { ImportsCard(state, actions) }
            item { StatusCard(state, actions) }
        }
    }
}

/** Marks off the part about files and models, which is looked at less often. */
@Composable
private fun Behind() {
    Text(
        stringResource(R.string.dashboard_device),
        Modifier.padding(top = Space.medium).semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
    )
}

@Composable
private fun Tests(study: StudyNow) {
    Section(R.string.dashboard_tests) {
        if (study.tests.isEmpty()) Text(stringResource(R.string.dashboard_tests_later))
        study.tests.forEach { Text(stringResource(R.string.dashboard_test_marks, it.marks, it.outOf)) }
    }
}

@Composable
private fun Section(
    @StringRes title: Int,
    quiet: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    StudyCard(stringResource(title), Modifier.testTag("section$title"), quiet, content)
}

@Composable
private fun RecentCard(
    state: DashboardState.Content,
    actions: DashboardActions,
) {
    Section(R.string.dashboard_recent, quiet = true) {
        if (state.recent.isEmpty()) Text(stringResource(R.string.dashboard_no_files))
        state.recent.forEach { document ->
            Text(document.title, Modifier.fillMaxWidth().clickable { actions.open(document.id) }.padding(vertical = 8.dp))
        }
    }
}

@Composable
private fun StatusCard(
    state: DashboardState.Content,
    actions: DashboardActions,
) {
    Section(R.string.dashboard_status, quiet = true) {
        Text(stringResource(R.string.dashboard_offline))
        ModelPurpose.entries.forEach { ModelLine(it, state) }
        GruOutlinedButton(onClick = actions.models) { Text(stringResource(R.string.dashboard_models)) }
    }
}

@StringRes
private fun nameOf(purpose: ModelPurpose): Int =
    when (purpose) {
        ModelPurpose.LANGUAGE -> R.string.dashboard_model_language
        ModelPurpose.SEARCH -> R.string.dashboard_model_search
        ModelPurpose.READING -> R.string.dashboard_model_reading
        ModelPurpose.FORMULA -> R.string.dashboard_model_formula
        ModelPurpose.QUESTIONS -> R.string.dashboard_model_questions
        ModelPurpose.HANDWRITING -> R.string.dashboard_model_handwriting
        ModelPurpose.SPEECH -> R.string.dashboard_model_speech
    }

/** One line of the status card: what a kind of model is for and whether it is there. */
@Composable
private fun ModelLine(
    purpose: ModelPurpose,
    state: DashboardState.Content,
) {
    val name = nameOf(purpose)
    val readiness =
        when (state.models[purpose] ?: Readiness.MISSING) {
            Readiness.READY -> R.string.dashboard_model_ready
            Readiness.ADDING -> R.string.dashboard_model_adding
            Readiness.MISSING -> R.string.dashboard_model_missing
        }
    val cloud = state.cloud?.takeIf { purpose == ModelPurpose.LANGUAGE || purpose == ModelPurpose.QUESTIONS }
    Text(
        when {
            cloud == null -> {
                stringResource(R.string.dashboard_model, stringResource(name), stringResource(readiness))
            }

            state.models[purpose] == Readiness.READY -> {
                stringResource(R.string.dashboard_model_cloud_backup, stringResource(name), cloud)
            }

            else -> {
                stringResource(R.string.dashboard_model_cloud, stringResource(name), cloud)
            }
        },
    )
}

@Composable
private fun ImportsCard(
    state: DashboardState.Content,
    actions: DashboardActions,
) {
    Section(R.string.dashboard_imports, quiet = true) {
        state.jobs.forEach { job ->
            val line =
                when {
                    job.error != null -> stringResource(R.string.dashboard_import_failed, job.name)
                    job.total > 0 -> stringResource(R.string.dashboard_import_pages, job.name, job.page, job.total)
                    else -> stringResource(R.string.dashboard_import_waiting, job.name)
                }
            Text(line)
        }
        Text(indexText(state.index))
        if (state.jobs.isNotEmpty()) {
            GruOutlinedButton(onClick = actions.library) { Text(stringResource(R.string.dashboard_library)) }
        }
    }
}

@Composable
private fun indexText(index: IndexStatus): String =
    when (index) {
        IndexStatus.Unknown -> stringResource(R.string.dashboard_index_checking)
        IndexStatus.Ready -> stringResource(R.string.dashboard_index_ready)
        is IndexStatus.Working -> stringResource(R.string.dashboard_index_working, index.done, index.total)
        is IndexStatus.Paused -> stringResource(R.string.dashboard_index_paused, index.done, index.total)
        is IndexStatus.Unavailable -> stringResource(R.string.dashboard_index_keywords)
    }
