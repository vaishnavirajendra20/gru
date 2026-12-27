package com.gru.app.feature.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gru.app.core.model.LearningGoal
import com.gru.app.ui.common.SureButton
import java.time.Instant
import java.time.ZoneId

internal fun LazyListScope.goals(
    goals: List<LearningGoal>,
    onAdd: (title: String, date: String, important: Boolean) -> Boolean,
    onRemove: (String) -> Unit,
) {
    item { Section(R.string.progress_goals) }
    items(goals, key = { "goal-" + it.id }) { goal ->
        Column(Modifier.fillMaxWidth()) {
            Text(goal.title, style = MaterialTheme.typography.titleMedium)
            goal.examDate?.let {
                val day = Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
                Text(stringResource(R.string.progress_goal_date, day.toString()))
            }
            SureButton(stringResource(R.string.progress_goal_remove)) { onRemove(goal.id) }
        }
    }
    item { NewGoal(onAdd) }
}

@Composable
private fun NewGoal(onAdd: (String, String, Boolean) -> Boolean) {
    var title by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf("") }
    var important by rememberSaveable { mutableStateOf(false) }
    var wrong by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.progress_goal_title)) })
        OutlinedTextField(
            date,
            { date = it },
            Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.progress_goal_when)) },
            isError = wrong,
            singleLine = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(important, { important = !important }, { Text(stringResource(R.string.progress_goal_important)) })
            Button(enabled = title.isNotBlank(), onClick = {
                wrong = !onAdd(title, date, important)
                if (!wrong) {
                    title = ""
                    date = ""
                    important = false
                }
            }) { Text(stringResource(R.string.progress_goal_add)) }
        }
    }
}
