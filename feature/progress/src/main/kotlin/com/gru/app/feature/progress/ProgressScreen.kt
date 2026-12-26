package com.gru.app.feature.progress

import androidx.compose.foundation.layout.Arrangement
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

@Composable
fun ProgressScreen(
    onBack: () -> Unit,
    model: ProgressViewModel = hiltViewModel(),
) {
    val state by model.state.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(Modifier.safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                TextButton(onClick = onBack) { Text(stringResource(R.string.progress_back)) }
                Text(
                    stringResource(R.string.progress_title),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(stringResource(if (state.loading) R.string.progress_loading else R.string.progress_note))
            }
            goals(state.goals, model::addGoal, model::removeGoal)
            mistakes(state.mistakes)
            topics(state, model::forgetTopic)
        }
    }
}

private fun LazyListScope.topics(
    state: ProgressState,
    onForget: (String) -> Unit,
) {
    item { Section(R.string.progress_topics) }
    if (!state.loading && state.topics.isEmpty()) item { Text(stringResource(R.string.progress_topics_empty)) }
    items(state.topics, key = { "topic-" + it.concept.id }) { TopicCard(it) { onForget(it.concept.id) } }
}

@Composable
internal fun Section(title: Int) {
    Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
}
