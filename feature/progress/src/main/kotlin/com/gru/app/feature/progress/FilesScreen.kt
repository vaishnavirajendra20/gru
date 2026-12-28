package com.gru.app.feature.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.learning.Agreement
import com.gru.app.core.learning.SharedDefinition
import com.gru.app.core.model.StudyConcept
import com.gru.app.ui.common.EmptyState
import com.gru.app.ui.common.ScreenHeader
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.readableWidth

/** What the student's files say about the same things, and how two of them differ. */
@Composable
fun FilesScreen(
    onBack: () -> Unit,
    model: FilesViewModel = hiltViewModel(),
) {
    val state by model.state.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            Modifier.safeDrawingPadding().padding(horizontal = Space.medium).readableWidth(),
            contentPadding = PaddingValues(vertical = Space.medium),
            verticalArrangement = Arrangement.spacedBy(Space.medium),
        ) {
            item {
                ScreenHeader(
                    stringResource(R.string.files_title),
                    stringResource(R.string.progress_back),
                    onBack,
                    stringResource(R.string.progress_loading).takeIf { state.loading },
                )
            }
            definitions(state, model::prefer)
            items(state.otherNames, key = { "name-" + it.first.id + it.second.id }) {
                Text(stringResource(R.string.files_other_name, it.first.name, it.second.name))
            }
            compare(state, model::pick)
        }
    }
}

private fun LazyListScope.definitions(
    state: FilesState,
    onPrefer: (String, String) -> Unit,
) {
    item { Section(R.string.files_defined_twice) }
    if (state.definitions.isEmpty() && !state.loading) item { EmptyState(stringResource(R.string.files_none)) }
    items(state.definitions, key = { "defined-" + it.concept.id }) { Definition(it, state.titles, onPrefer) }
}

@Composable
private fun Definition(
    shared: SharedDefinition,
    titles: Map<String, String>,
    onPrefer: (String, String) -> Unit,
) {
    Panel {
        Text(shared.concept.name, style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(
                when (shared.agreement) {
                    Agreement.SAME_WORDS -> R.string.files_same
                    Agreement.DIFFERENT_WORDS -> R.string.files_different
                    Agreement.DISAGREE -> R.string.files_disagree
                },
            ),
            style = MaterialTheme.typography.labelLarge,
        )
        shared.sources.forEach { source ->
            Text(source.quote)
            val cited = stringResource(R.string.files_cited, titles[source.documentId].orEmpty(), source.page)
            Text(cited, style = MaterialTheme.typography.bodySmall)
            if (shared.concept.preferredDocumentId == source.documentId) {
                Text(stringResource(R.string.files_chosen))
            } else {
                TextButton(onClick = { onPrefer(shared.concept.id, source.documentId) }) {
                    Text(stringResource(R.string.files_choose))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.compare(
    state: FilesState,
    onPick: (String) -> Unit,
) {
    if (state.titles.size < 2) return
    item { Section(R.string.files_compare) }
    item {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.titles.forEach { (id, title) -> FilterChip(id in state.picked, { onPick(id) }, { Text(title) }) }
        }
    }
    val comparison = state.comparison ?: return
    val (first, second) = state.picked.map { state.titles[it].orEmpty() }
    item { Group(stringResource(R.string.files_in_both), comparison.shared) }
    item { Group(stringResource(R.string.files_only_in, first), comparison.onlyFirst) }
    item { Group(stringResource(R.string.files_only_in, second), comparison.onlySecond) }
}

@Composable
private fun Group(
    title: String,
    concepts: List<StudyConcept>,
) {
    Panel {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(concepts.joinToString { it.name }.ifEmpty { stringResource(R.string.files_nothing) })
    }
}
