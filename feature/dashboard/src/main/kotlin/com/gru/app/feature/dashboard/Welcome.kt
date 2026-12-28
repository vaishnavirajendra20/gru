package com.gru.app.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.gru.app.ui.common.Space
import java.util.Calendar

private const val NOON = 12
private const val EVENING = 17
private const val MORNING = 4

/** Good morning from four, afternoon from noon, evening from five and through the night. */
internal fun greetingFor(hour: Int): Int =
    when (hour) {
        in MORNING until NOON -> R.string.dashboard_morning
        in NOON until EVENING -> R.string.dashboard_afternoon
        else -> R.string.dashboard_evening
    }

/** The greeting and the ways into the rest of the app. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Welcome(actions: DashboardActions) {
    val greeting = remember { greetingFor(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
    Column(Modifier.padding(top = Space.large), verticalArrangement = Arrangement.spacedBy(Space.small)) {
        Text(
            stringResource(greeting),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        // Four buttons do not fit side by side on a narrow screen; they wrap rather than break a word.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Space.small),
            verticalArrangement = Arrangement.spacedBy(Space.small),
        ) {
            OutlinedButton(onClick = actions.library) { Text(stringResource(R.string.dashboard_library)) }
            OutlinedButton(onClick = actions.ask) { Text(stringResource(R.string.dashboard_ask)) }
            OutlinedButton(onClick = actions.notebooks) { Text(stringResource(R.string.dashboard_notebooks)) }
            OutlinedButton(onClick = actions.progress) { Text(stringResource(R.string.dashboard_progress)) }
        }
    }
}

/** The largest thing on Home: the file to go on with, and how far through it the student is. */
@Composable
internal fun ContinueCard(
    reading: Reading?,
    actions: DashboardActions,
) {
    Card(
        Modifier.fillMaxWidth().testTag("section${R.string.dashboard_continue}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(Space.large), verticalArrangement = Arrangement.spacedBy(Space.small)) {
            Text(
                stringResource(R.string.dashboard_continue),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            if (reading == null) {
                Text(stringResource(R.string.dashboard_nothing_open))
            } else {
                Text(reading.title, style = MaterialTheme.typography.headlineSmall)
                if (reading.pageCount > 0) {
                    LinearProgressIndicator({ reading.page.toFloat() / reading.pageCount }, Modifier.fillMaxWidth())
                }
                Text(stringResource(R.string.dashboard_page, reading.page, reading.pageCount))
                Button(onClick = { actions.open(reading.id) }) { Text(stringResource(R.string.dashboard_resume)) }
            }
        }
    }
}
