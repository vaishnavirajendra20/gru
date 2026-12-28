package com.gru.app.feature.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.ui.common.EmptyState
import com.gru.app.ui.common.GruButton
import com.gru.app.ui.common.ScreenHeader
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.readableWidth

@Composable
fun ProgressScreen(
    onBack: () -> Unit,
    onRevise: () -> Unit,
    onFiles: () -> Unit,
    model: ProgressViewModel = hiltViewModel(),
) {
    val state by model.state.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            Modifier.safeDrawingPadding().padding(horizontal = Space.medium).readableWidth(),
            contentPadding = PaddingValues(vertical = Space.medium),
            verticalArrangement = Arrangement.spacedBy(Space.medium),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.small)) {
                    ScreenHeader(
                        stringResource(R.string.progress_title),
                        stringResource(R.string.progress_back),
                        onBack,
                        stringResource(if (state.loading) R.string.progress_loading else R.string.progress_note),
                    )
                    GruButton(onClick = onRevise) { Text(stringResource(R.string.revision_open)) }
                    TextButton(onClick = onFiles) { Text(stringResource(R.string.files_open)) }
                }
            }
            state.overview?.let { item { OverviewCard(it) } }
            goals(state.goals, model::addGoal, model::removeGoal)
            mistakes(state.mistakes)
            topics(state, TopicActions(model::forgetTopic, model::unlink, model::addNeed))
            item { ExportButton(state.exported, model::export) }
        }
    }
}

private fun LazyListScope.topics(
    state: ProgressState,
    actions: TopicActions,
) {
    item { Section(R.string.progress_topics) }
    if (!state.loading && state.topics.isEmpty()) item { EmptyState(stringResource(R.string.progress_topics_empty)) }
    val names = state.topics.associate { it.concept.id to it.concept.name }
    items(state.topics, key = { "topic-" + it.concept.id }) { TopicCard(it, state.graph, names, actions) }
}

@Composable
internal fun Section(title: Int) {
    Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
}
