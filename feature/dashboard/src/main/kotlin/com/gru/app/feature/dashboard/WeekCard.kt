package com.gru.app.feature.dashboard

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.StudyCard
import java.time.LocalDate
import java.time.format.TextStyle

private val BARS = 72.dp
private val BAR_LEAST = 3.dp
private val BAR_WIDE = 24.dp
private val FIGURE_LEAST = 88.dp
private const val GRIDLINES = 3
private const val SCALE_LEAST = 10

/** The last seven days as three figures and a small chart, and the marks reached so far. */
@Composable
internal fun WeekCard(week: StudyWeek) {
    StudyCard(stringResource(R.string.dashboard_week), Modifier.testTag("section${R.string.dashboard_week}")) {
        if (week.days == 0 && week.total == 0) {
            Quiet(stringResource(R.string.dashboard_week_none))
        } else {
            Figures(week)
            Bars(week)
        }
        if (week.earned.isNotEmpty()) {
            val names = week.earned.map { stringResource(it.title) }
            Quiet(stringResource(R.string.dashboard_earned, names.joinToString(", ")))
        }
        week.next?.let { Quiet(stringResource(R.string.dashboard_next, stringResource(it.title))) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Figures(week: StudyWeek) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Space.small),
        verticalArrangement = Arrangement.spacedBy(Space.small),
    ) {
        val block = Modifier.weight(1f).widthIn(min = FIGURE_LEAST)
        Figure(stringResource(R.string.dashboard_minutes, week.total), stringResource(R.string.dashboard_week_total), block)
        Figure(stringResource(R.string.dashboard_minutes, week.average), stringResource(R.string.dashboard_week_average), block)
        Figure(
            week.days.toString(),
            pluralStringResource(R.plurals.dashboard_week_days, week.days),
            block,
        )
    }
}

@Composable
private fun Figure(
    value: String,
    label: String,
    modifier: Modifier,
) {
    Column(
        modifier
            .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.medium)
            .padding(Space.small)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@Composable
private fun Bars(week: StudyWeek) {
    // Against the longest day, not the goal, so that short days can still be told apart.
    val most = maxOf(week.minutes.max(), SCALE_LEAST)
    val grown = remember { Animatable(0f) }
    LaunchedEffect(week.minutes) { grown.animateTo(1f) }
    val line = MaterialTheme.colorScheme.outlineVariant
    Row(Modifier.fillMaxWidth().padding(top = Space.small), horizontalArrangement = Arrangement.spacedBy(Space.small)) {
        week.minutes.forEachIndexed { at, minutes ->
            val today = at == week.minutes.lastIndex
            Day(
                week.firstDay + at,
                minutes,
                today,
                Modifier.weight(1f),
            ) {
                Box(
                    Modifier.fillMaxWidth().height(BARS).drawBehind {
                        repeat(GRIDLINES) {
                            val y = size.height * it / GRIDLINES
                            drawLine(line, Offset(-Space.small.toPx(), y), Offset(size.width, y))
                        }
                    },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val tall = (BARS * (minutes.toFloat() / most) * grown.value).coerceAtLeast(BAR_LEAST)
                    val colors = MaterialTheme.colorScheme
                    val color =
                        when {
                            minutes == 0 -> colors.outlineVariant
                            today -> colors.primary
                            else -> colors.primary.copy(alpha = 0.55f)
                        }
                    Box(
                        Modifier
                            .widthIn(max = BAR_WIDE)
                            .fillMaxWidth()
                            .height(tall)
                            .background(color, RoundedCornerShape(6.dp)),
                    )
                }
            }
        }
    }
}

/** One day of the chart, said as a whole: its name and how long. */
@Composable
private fun Day(
    epochDay: Long,
    minutes: Int,
    today: Boolean,
    modifier: Modifier,
    bar: @Composable () -> Unit,
) {
    val locale = LocalLocale.current.platformLocale
    val day = LocalDate.ofEpochDay(epochDay).dayOfWeek
    val said = stringResource(R.string.dashboard_bar, day.getDisplayName(TextStyle.FULL, locale), minutes)
    Column(
        modifier.clearAndSetSemantics { contentDescription = said },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        bar()
        Text(
            day.getDisplayName(TextStyle.NARROW, locale),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (today) FontWeight.Bold else null,
            color = if (today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
