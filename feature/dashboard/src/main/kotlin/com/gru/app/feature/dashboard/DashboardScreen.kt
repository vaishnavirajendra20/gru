package com.gru.app.feature.dashboard

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.retrieval.IndexStatus

@Composable
fun DashboardScreen(
    actions: DashboardActions,
    viewModel: DashboardViewModel = hiltViewModel(),
    calm: Boolean = false,
    study: StudyViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val now by study.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { study.load() }
    DashboardContent(
        state,
        DashboardActions(actions.open, actions.library, actions.ask, actions.models, viewModel::retry, actions.notebooks, actions.progress),
        calm,
        now,
    )
}

@Composable
fun DashboardContent(
    state: DashboardState,
    actions: DashboardActions,
    calm: Boolean = false,
    study: StudyNow = StudyNow(),
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (state) {
            DashboardState.Loading -> {
                Centred { CircularProgressIndicator(Modifier.testTag("loading")) }
            }

            DashboardState.Failed -> {
                Centred {
                    Text(stringResource(R.string.dashboard_failed))
                    Button(onClick = actions.retry) { Text(stringResource(R.string.dashboard_retry)) }
                }
            }

            is DashboardState.Content -> {
                Sections(state, actions, calm, study)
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

/** One column on a narrow screen, two or three on a tablet. */
@Composable
private fun Sections(
    state: DashboardState.Content,
    actions: DashboardActions,
    calm: Boolean,
    study: StudyNow,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(320.dp),
        modifier = Modifier.safeDrawingPadding().padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { Header(actions) }
        item { ContinueCard(state.reading, actions) }
        // Kept short: where the student was, and what to revise (UX spec 7).
        if (calm) {
            item { Revision(study) }
        } else {
            item { RecentCard(state, actions) }
            item { StatusCard(state, actions) }
            item { ImportsCard(state, actions) }
            item { Goals(study) }
            item { Revision(study) }
            item { Tests(study) }
        }
    }
}

@Composable
private fun Goals(study: StudyNow) {
    Section(R.string.dashboard_goals) {
        if (study.goals.isEmpty()) Text(stringResource(R.string.dashboard_goals_later))
        study.goals.forEach { Text(it) }
    }
}

@Composable
private fun Revision(study: StudyNow) {
    Section(R.string.dashboard_revision) {
        if (study.topics.isEmpty()) Text(stringResource(R.string.dashboard_revision_later))
        study.topics.forEach { Text(it) }
    }
}

@Composable
private fun Tests(study: StudyNow) {
    Section(R.string.dashboard_tests) {
        if (study.tests.isEmpty()) Text(stringResource(R.string.dashboard_tests_later))
        study.tests.forEach { Text(stringResource(R.string.dashboard_test_marks, it.marks, it.outOf)) }
    }
}

@Composable
private fun Header(actions: DashboardActions) {
    Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.dashboard_title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        // Three buttons do not fit side by side on a narrow screen; they wrap rather than break a word.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = actions.library) { Text(stringResource(R.string.dashboard_library)) }
            OutlinedButton(onClick = actions.ask) { Text(stringResource(R.string.dashboard_ask)) }
            OutlinedButton(onClick = actions.notebooks) { Text(stringResource(R.string.dashboard_notebooks)) }
            OutlinedButton(onClick = actions.progress) { Text(stringResource(R.string.dashboard_progress)) }
        }
    }
}

@Composable
private fun Section(
    @StringRes title: Int,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(Modifier.fillMaxWidth().testTag("section$title")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun ContinueCard(
    reading: Reading?,
    actions: DashboardActions,
) {
    Section(R.string.dashboard_continue) {
        if (reading == null) {
            Text(stringResource(R.string.dashboard_nothing_open))
        } else {
            Text(reading.title, style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.dashboard_page, reading.page, reading.pageCount))
            Button(onClick = { actions.open(reading.id) }) { Text(stringResource(R.string.dashboard_resume)) }
        }
    }
}

@Composable
private fun RecentCard(
    state: DashboardState.Content,
    actions: DashboardActions,
) {
    Section(R.string.dashboard_recent) {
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
    Section(R.string.dashboard_status) {
        Text(stringResource(R.string.dashboard_offline))
        ModelPurpose.entries.forEach { purpose ->
            val name =
                when (purpose) {
                    ModelPurpose.LANGUAGE -> R.string.dashboard_model_language
                    ModelPurpose.SEARCH -> R.string.dashboard_model_search
                    ModelPurpose.READING -> R.string.dashboard_model_reading
                    ModelPurpose.FORMULA -> R.string.dashboard_model_formula
                    ModelPurpose.QUESTIONS -> R.string.dashboard_model_questions
                    ModelPurpose.HANDWRITING -> R.string.dashboard_model_handwriting
                    ModelPurpose.SPEECH -> R.string.dashboard_model_speech
                }
            val readiness =
                when (state.models[purpose] ?: Readiness.MISSING) {
                    Readiness.READY -> R.string.dashboard_model_ready
                    Readiness.ADDING -> R.string.dashboard_model_adding
                    Readiness.MISSING -> R.string.dashboard_model_missing
                }
            Text(stringResource(R.string.dashboard_model, stringResource(name), stringResource(readiness)))
        }
        OutlinedButton(onClick = actions.models) { Text(stringResource(R.string.dashboard_models)) }
    }
}

@Composable
private fun ImportsCard(
    state: DashboardState.Content,
    actions: DashboardActions,
) {
    Section(R.string.dashboard_imports) {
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
            OutlinedButton(onClick = actions.library) { Text(stringResource(R.string.dashboard_library)) }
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
