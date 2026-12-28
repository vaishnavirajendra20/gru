package com.gru.app.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.StudyCard
import java.time.LocalDate
import java.time.format.TextStyle

private val BARS = 72.dp
private val BAR_LEAST = 3.dp

/** Today against the daily goal, which can be moved. Falling short is not remarked on. */
@Composable
internal fun TodayCard(
    week: StudyWeek,
    onGoal: (Int?) -> Unit,
) {
    StudyCard(stringResource(R.string.dashboard_today), Modifier.testTag("section${R.string.dashboard_today}")) {
        Text(
            stringResource(R.string.dashboard_today_of, week.today, week.goal),
            style = MaterialTheme.typography.headlineSmall,
        )
        LinearProgressIndicator({ (week.today.toFloat() / week.goal).coerceAtMost(1f) }, Modifier.fillMaxWidth())
        if (week.today >= week.goal) Text(stringResource(R.string.dashboard_goal_met))
        Text(
            stringResource(if (week.ownGoal) R.string.dashboard_goal_own else R.string.dashboard_goal_usual),
            style = MaterialTheme.typography.bodySmall,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.small)) {
            val less = stringResource(R.string.dashboard_goal_less)
            val more = stringResource(R.string.dashboard_goal_more)
            OutlinedButton(
                onClick = { onGoal(week.goal - OWN_GOAL_STEP) },
                Modifier.semantics { contentDescription = less },
                enabled = week.goal > OWN_GOAL_LEAST,
            ) { Text("−") }
            OutlinedButton(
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

/** The last seven days as figures and bars, and the marks reached so far. */
@Composable
internal fun WeekCard(week: StudyWeek) {
    StudyCard(stringResource(R.string.dashboard_week), Modifier.testTag("section${R.string.dashboard_week}")) {
        Text(stringResource(R.string.dashboard_week_total, week.total))
        Text(stringResource(R.string.dashboard_week_average, week.average))
        Text(pluralStringResource(R.plurals.dashboard_week_days, week.days, week.days))
        Bars(week)
        if (week.earned.isNotEmpty()) {
            val names = week.earned.map { stringResource(it.title) }
            Text(stringResource(R.string.dashboard_earned, names.joinToString(", ")), style = MaterialTheme.typography.bodySmall)
        }
        week.next?.let {
            Text(stringResource(R.string.dashboard_next, stringResource(it.title)), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Bars(week: StudyWeek) {
    val most = maxOf(week.goal, week.minutes.max())
    val locale = LocalLocale.current.platformLocale
    Row(Modifier.fillMaxWidth().padding(top = Space.small), horizontalArrangement = Arrangement.spacedBy(Space.small)) {
        week.minutes.forEachIndexed { at, minutes ->
            val day = LocalDate.ofEpochDay(week.firstDay + at).dayOfWeek
            val said = stringResource(R.string.dashboard_bar, day.getDisplayName(TextStyle.FULL, locale), minutes)
            Column(
                Modifier.weight(1f).clearAndSetSemantics { contentDescription = said },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.height(BARS), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height((BARS * (minutes.toFloat() / most)).coerceAtLeast(BAR_LEAST))
                            .background(
                                if (minutes > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(4.dp),
                            ),
                    )
                }
                Text(day.getDisplayName(TextStyle.NARROW, locale), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private val Achievement.title
    get() =
        when (this) {
            Achievement.FIRST_DAY -> R.string.dashboard_mark_first
            Achievement.SEVEN_DAYS -> R.string.dashboard_mark_seven_days
            Achievement.FIVE_HOURS -> R.string.dashboard_mark_five_hours
            Achievement.THIRTY_DAYS -> R.string.dashboard_mark_thirty_days
            Achievement.TWENTY_FIVE_HOURS -> R.string.dashboard_mark_many_hours
        }
