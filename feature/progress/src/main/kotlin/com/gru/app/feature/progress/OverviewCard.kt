package com.gru.app.feature.progress

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gru.app.core.learning.Overview
import java.text.DateFormat
import java.util.Date

/** The whole record in counts, each of which can be checked against the topics below. */
@Composable
internal fun OverviewCard(overview: Overview) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Section(R.string.overview_title)
        Text(stringResource(R.string.overview_practised, overview.practised))
        Text(stringResource(R.string.overview_shown, overview.shown))
        Text(stringResource(R.string.overview_revision, overview.needsRevision))
        val trend = overview.trend
        if (trend == null) {
            Text(stringResource(R.string.overview_no_trend), style = MaterialTheme.typography.bodySmall)
        } else {
            Text(
                stringResource(
                    R.string.overview_trend,
                    trend.earlierRight,
                    trend.earlierOf,
                    trend.laterRight,
                    trend.laterOf,
                ),
            )
        }
        if (overview.tests.isNotEmpty()) Text(stringResource(R.string.overview_tests))
        overview.tests.forEach {
            val day = DateFormat.getDateInstance().format(Date(it.at))
            Text(stringResource(R.string.overview_test, day, it.marks, it.outOf))
        }
    }
}

@Composable
internal fun ExportButton(
    written: Boolean?,
    onExport: (Uri) -> Unit,
) {
    val save =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            uri?.let(onExport)
        }
    TextButton(onClick = { save.launch("gru-learning.json") }) { Text(stringResource(R.string.overview_export)) }
    written?.let { Text(stringResource(if (it) R.string.overview_exported else R.string.overview_export_failed)) }
}
