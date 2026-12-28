package com.gru.app.feature.dashboard

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gru.app.ui.common.GruOutlinedButton
import com.gru.app.ui.common.LocalStatusColors
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.StudyCard

private val RING = 96.dp
private val RING_THICK = 9.dp
private const val PERCENT = 100

/** Today against the daily goal, which can be moved. Falling short is not remarked on. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TodayCard(
    week: StudyWeek,
    onGoal: (Int?) -> Unit,
) {
    StudyCard(stringResource(R.string.dashboard_today), Modifier.testTag("section${R.string.dashboard_today}")) {
        val met = week.today >= week.goal
        Row(horizontalArrangement = Arrangement.spacedBy(Space.medium), verticalAlignment = Alignment.CenterVertically) {
            Ring(week, met)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.small)) {
                Text(
                    stringResource(R.string.dashboard_today_of, week.today, week.goal),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    if (met) {
                        stringResource(R.string.dashboard_goal_met)
                    } else {
                        stringResource(R.string.dashboard_goal_to_go, week.goal - week.today)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                Quiet(stringResource(if (week.ownGoal) R.string.dashboard_goal_own else R.string.dashboard_goal_usual))
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.small)) {
            val less = stringResource(R.string.dashboard_goal_less)
            val more = stringResource(R.string.dashboard_goal_more)
            GruOutlinedButton(
                onClick = { onGoal(week.goal - OWN_GOAL_STEP) },
                Modifier.semantics { contentDescription = less },
                enabled = week.goal > OWN_GOAL_LEAST,
            ) { Text("−") }
            GruOutlinedButton(
                onClick = { onGoal(week.goal + OWN_GOAL_STEP) },
                Modifier.semantics { contentDescription = more },
                enabled = week.goal < OWN_GOAL_MOST,
            ) { Text("+") }
            if (week.ownGoal) {
                TextButton(onClick = { onGoal(null) }) { Text(stringResource(R.string.dashboard_goal_auto)) }
            }
        }
    }
}

/** How much of the goal is done, filling up from nothing; green once it is all done. */
@Composable
private fun Ring(
    week: StudyWeek,
    met: Boolean,
) {
    val share = (week.today.toFloat() / week.goal).coerceAtMost(1f)
    val filled = remember { Animatable(0f) }
    LaunchedEffect(share) { filled.animateTo(share) }
    Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { filled.value },
            modifier = Modifier.size(RING),
            color = if (met) LocalStatusColors.current.success else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.secondaryContainer,
            strokeWidth = RING_THICK,
            gapSize = 0.dp,
        )
        Text(
            stringResource(R.string.dashboard_percent, (share * PERCENT).toInt()),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}
