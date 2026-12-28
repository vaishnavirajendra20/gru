package com.gru.app.feature.testbook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.assessment.Preset
import com.gru.app.core.assessment.RequestProblem
import com.gru.app.core.model.Level
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.TestConfig
import com.gru.app.core.model.TestMode
import com.gru.app.ui.common.ScreenHeader
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.readableWidth

private val COUNTS = listOf(3, 5, 10, 15, 20)
private const val PAGE_DIGITS = 4

/** Plan T7.1.1: what to be tested on, and how. */
@Composable
fun TestSetupScreen(
    onBack: (() -> Unit)?,
    onStart: (TestConfig) -> Unit,
    viewModel: TestSetupViewModel = hiltViewModel(),
) {
    val setup by viewModel.setup.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.refresh() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            Modifier.safeDrawingPadding().padding(horizontal = Space.medium).readableWidth(),
            verticalArrangement = Arrangement.spacedBy(Space.medium),
        ) {
            item { ScreenHeader(stringResource(R.string.test_setup_title), stringResource(R.string.test_back), onBack) }
            item { Presets(viewModel::use) }
            item { Group { Modes(setup, viewModel::change) } }
            if (setup.mode == TestMode.PAST_PAPER) {
                paperChoices(setup, viewModel::change)
            } else {
                item { Heading(R.string.test_sources) }
                if (setup.documents.isEmpty()) item { Text(stringResource(R.string.test_no_files)) }
                items(setup.documents, key = { it.id }) { document ->
                    val on = document.id in setup.chosen
                    FilterChip(
                        on,
                        { viewModel.change { it.copy(chosen = if (on) it.chosen - document.id else it.chosen + document.id) } },
                        { Text(document.title) },
                    )
                }
                item { Pages(setup, viewModel::change) }
                item { Group { Questions(setup, viewModel::change) } }
            }
            item { Timing(setup, viewModel::change) }
            item {
                Column(Modifier.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    setup.problems.forEach { Text(stringResource(it.words()), color = MaterialTheme.colorScheme.error) }
                    Button(onClick = { onStart(setup.config) }, enabled = setup.problems.isEmpty()) {
                        Text(stringResource(R.string.test_make))
                    }
                }
            }
        }
    }
}

/** Sets one set of choices apart from the next. */
@Composable
private fun Group(content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Box(Modifier.padding(Space.medium)) { content() }
    }
}

@Composable
private fun Heading(text: Int) {
    Text(stringResource(text), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun Presets(onUse: (Preset) -> Unit) {
    val names = stringArrayResource(R.array.test_presets)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Preset.entries.forEach { TextButton(onClick = { onUse(it) }) { Text(names[it.ordinal]) } }
    }
}

@Composable
private fun <T> Chips(
    all: List<T>,
    chosen: (T) -> Boolean,
    name: @Composable (T) -> String,
    onPick: (T) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        all.forEach { FilterChip(chosen(it), { onPick(it) }, { Text(name(it)) }) }
    }
}

@Composable
private fun Modes(
    setup: Setup,
    change: ((Setup) -> Setup) -> Unit,
) {
    val names = stringArrayResource(R.array.test_modes)
    Column {
        Heading(R.string.test_mode)
        Chips(TestMode.entries, { it == setup.mode }, { names[it.ordinal] }) { mode -> change { it.copy(mode = mode) } }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.paperChoices(
    setup: Setup,
    change: ((Setup) -> Setup) -> Unit,
) {
    item {
        Heading(R.string.test_paper)
        Chips(setup.documents, { it.id == setup.paperId }, { it.title }) { paper -> change { it.copy(paperId = paper.id) } }
    }
    item {
        Heading(R.string.test_scheme)
        Chips(setup.documents, { it.id == setup.schemeId }, { it.title }) { scheme ->
            change { it.copy(schemeId = scheme.id.takeIf { id -> id != it.schemeId }) }
        }
    }
}

@Composable
private fun NumberField(
    value: String,
    label: Int,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value,
        { onChange(it.filter(Char::isDigit).take(PAGE_DIGITS)) },
        Modifier.width(140.dp),
        label = { Text(stringResource(label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

@Composable
private fun Pages(
    setup: Setup,
    change: ((Setup) -> Setup) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (setup.chosen.size == 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(setup.firstPage, R.string.test_first_page) { typed -> change { it.copy(firstPage = typed) } }
                NumberField(setup.lastPage, R.string.test_last_page) { typed -> change { it.copy(lastPage = typed) } }
            }
        }
        setup.coverage?.let { Text(stringResource(R.string.test_coverage, it.covered, it.parts)) }
    }
}

@Composable
private fun Questions(
    setup: Setup,
    change: ((Setup) -> Setup) -> Unit,
) {
    val types = stringArrayResource(R.array.test_types)
    val levels = stringArrayResource(R.array.test_levels)
    Column {
        Heading(R.string.test_count)
        Chips(COUNTS, { it == setup.count }, { it.toString() }) { count -> change { it.copy(count = count) } }
        Heading(R.string.test_kinds)
        Chips(QuestionType.entries, { it in setup.types }, { types[it.ordinal] }) { type ->
            change { it.copy(types = if (type in it.types) it.types - type else it.types + type) }
        }
        Heading(R.string.test_easiest)
        Chips(Level.entries, { it == setup.from }, { levels[it.ordinal] }) { level -> change { it.copy(from = level) } }
        Heading(R.string.test_hardest)
        Chips(Level.entries, { it == setup.to }, { levels[it.ordinal] }) { level -> change { it.copy(to = level) } }
    }
}

@Composable
private fun Timing(
    setup: Setup,
    change: ((Setup) -> Setup) -> Unit,
) {
    NumberField(setup.minutes, R.string.test_minutes) { typed -> change { it.copy(minutes = typed) } }
}

private fun RequestProblem.words() =
    when (this) {
        RequestProblem.NO_SOURCE -> R.string.test_problem_source
        RequestProblem.BAD_PAGES -> R.string.test_problem_pages
        RequestProblem.BAD_COUNT -> R.string.test_problem_count
        RequestProblem.NO_TYPE -> R.string.test_problem_type
        RequestProblem.LEVELS_REVERSED -> R.string.test_problem_levels
        RequestProblem.BAD_TIME -> R.string.test_problem_time
        RequestProblem.LANGUAGE -> R.string.test_problem_language
        RequestProblem.NO_PAPER -> R.string.test_problem_paper
    }
