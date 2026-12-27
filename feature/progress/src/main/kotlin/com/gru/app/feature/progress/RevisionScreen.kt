package com.gru.app.feature.progress

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.learning.Reason

private val TIMES = listOf(10, 20, 40)

@Composable
fun RevisionScreen(
    onBack: () -> Unit,
    model: RevisionViewModel = hiltViewModel(),
) {
    val state by model.state.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(Modifier.safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item { Head(state, onBack, model::time) }
            sitting(state, model)
            countdowns(state.countdowns)
            why(state)
            item { ReminderSwitch(state.reminders, model::remind) }
            dismissed(state, model)
        }
    }
}

@Composable
private fun Head(
    state: RevisionState,
    onBack: () -> Unit,
    onTime: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.progress_back)) }
        Text(
            stringResource(R.string.revision_title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(stringResource(R.string.revision_time))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TIMES.forEach {
                FilterChip(state.minutes == it, { onTime(it) }, { Text(stringResource(R.string.revision_minutes, it)) })
            }
        }
    }
}

private fun LazyListScope.sitting(
    state: RevisionState,
    model: RevisionViewModel,
) {
    val item = state.queue.firstOrNull()
    if (item == null) {
        item { Text(stringResource(if (state.loading) R.string.progress_loading else R.string.revision_done)) }
        return
    }
    item(key = "card-" + item.id) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(pluralStringResource(R.plurals.revision_left, state.queue.size, state.queue.size))
            RevisionCard(item, state.shown, model)
        }
    }
}

private fun LazyListScope.countdowns(all: List<Countdown>) {
    items(all, key = { "exam-" + it.goal.id }) {
        Column(Modifier.fillMaxWidth()) {
            Text(it.goal.title, style = MaterialTheme.typography.titleMedium)
            Text(pluralStringResource(R.plurals.revision_days, it.days, it.days))
            if (it.perDay > 0) Text(pluralStringResource(R.plurals.revision_per_day, it.perDay, it.perDay))
        }
    }
}

private fun LazyListScope.why(state: RevisionState) {
    if (state.recommendations.isEmpty()) return
    item { Section(R.string.revision_why) }
    items(state.recommendations, key = { "why-" + it.topic.concept.id }) { recommendation ->
        Column(Modifier.fillMaxWidth()) {
            Text(recommendation.topic.concept.name, style = MaterialTheme.typography.titleMedium)
            val reasons = recommendation.reasons.map { stringResource(text(it)) }
            Text(reasons.joinToString(" · "))
        }
    }
}

private fun LazyListScope.dismissed(
    state: RevisionState,
    model: RevisionViewModel,
) {
    if (state.dismissed.isEmpty()) return
    item { Section(R.string.revision_dismissed) }
    items(state.dismissed, key = { "gone-" + it.id }) {
        Column(Modifier.fillMaxWidth()) {
            Text(it.front)
            TextButton(onClick = { model.bringBack(it) }) { Text(stringResource(R.string.revision_bring_back)) }
        }
    }
}

/** Off until the student turns it on; the notification says only that revision is waiting. */
@Composable
private fun ReminderSwitch(
    on: Boolean,
    onChange: (Boolean) -> Unit,
) {
    var refused by rememberSaveable { mutableStateOf(false) }
    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            refused = !granted
            if (granted) onChange(true)
        }
    val change = { wanted: Boolean ->
        if (wanted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onChange(wanted)
        }
    }
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = change),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.revision_remind), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.revision_remind_note), style = MaterialTheme.typography.bodySmall)
        }
        Switch(on, onCheckedChange = null)
    }
    if (refused && !on) Text(stringResource(R.string.revision_remind_refused), color = MaterialTheme.colorScheme.error)
}

private fun text(reason: Reason) =
    when (reason) {
        Reason.MISTAKE -> R.string.reason_mistake
        Reason.SLIPPED -> R.string.reason_slipped
        Reason.STALE -> R.string.reason_stale
        Reason.SEEMS_HARD -> R.string.reason_hard
        Reason.NOT_YET_SHOWN -> R.string.reason_not_shown
        Reason.NEEDED_BY_OTHER -> R.string.reason_needed
        Reason.EXAM -> R.string.reason_exam
    }
