package com.gru.app.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gru.app.core.learning.MasteryState
import com.gru.app.core.learning.Reason
import com.gru.app.core.model.Notebook
import com.gru.app.ui.common.LETTERING
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.StudyCard
import com.gru.app.ui.common.coverOf
import java.text.DateFormat
import java.util.Date

private val ROW = 48.dp
private val DOT = 10.dp
private val BOOK_WIDE = 72.dp
private val BOOK_TALL = 96.dp

/** From this many days out an exam is marked as coming soon. */
private const val SOON_DAYS = 14

/** Topics to go back to, each opening the passage it came from, or Progress where no passage is kept. */
@Composable
internal fun RevisionSection(
    topics: List<RevisionTopic>,
    actions: DashboardActions,
) {
    StudyCard(stringResource(R.string.dashboard_revision), Modifier.testTag("section${R.string.dashboard_revision}")) {
        if (topics.isEmpty()) Quiet(stringResource(R.string.dashboard_revision_later))
        topics.forEach { topic ->
            val open = { topic.documentId?.let { actions.openSource(it, topic.quote) } ?: actions.progress() }
            Row(
                Modifier.fillMaxWidth().heightIn(min = ROW).clickable(onClick = open),
                horizontalArrangement = Arrangement.spacedBy(Space.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Dot(MaterialTheme.colorScheme.tertiary)
                Column(Modifier.weight(1f)) {
                    Text(topic.name, style = MaterialTheme.typography.titleSmall)
                    topic.reason?.let { Quiet(stringResource(it.words)) }
                }
                Tag(stringResource(topic.state.words))
            }
        }
    }
}

@Composable
private fun Dot(color: Color) {
    Box(Modifier.size(DOT).background(color, CircleShape))
}

/** A short tinted label; the words carry the meaning. */
@Composable
private fun Tag(
    text: String,
    soon: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = if (soon) colors.tertiaryContainer else colors.secondaryContainer,
        contentColor = if (soon) colors.onTertiaryContainer else colors.onSecondaryContainer,
        shape = MaterialTheme.shapes.small,
    ) {
        Text(text, Modifier.padding(horizontal = Space.small, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun GoalsSection(goals: List<Upcoming>) {
    StudyCard(stringResource(R.string.dashboard_goals), Modifier.testTag("section${R.string.dashboard_goals}")) {
        if (goals.isEmpty()) Quiet(stringResource(R.string.dashboard_goals_later))
        goals.forEach { goal ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(goal.title, style = MaterialTheme.typography.titleSmall)
                    goal.examDate?.let { Quiet(DateFormat.getDateInstance().format(Date(it))) }
                }
                goal.daysLeft?.let { days ->
                    val left =
                        if (days == 0) {
                            stringResource(R.string.dashboard_exam_today)
                        } else {
                            pluralStringResource(R.plurals.dashboard_exam_days, days, days)
                        }
                    Tag(left, soon = days <= SOON_DAYS)
                }
            }
        }
    }
}

/** A few notebooks as small books, those opened lately first. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NotebooksSection(
    notebooks: List<Notebook>,
    actions: DashboardActions,
) {
    val title = R.string.dashboard_your_notebooks
    StudyCard(stringResource(title), Modifier.testTag("section$title")) {
        if (notebooks.isEmpty()) Quiet(stringResource(R.string.dashboard_no_notebooks))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Space.medium),
            verticalArrangement = Arrangement.spacedBy(Space.medium),
        ) {
            notebooks.forEach { notebook ->
                Surface(
                    onClick = { actions.notebook(notebook.id) },
                    modifier = Modifier.size(BOOK_WIDE, BOOK_TALL),
                    color = coverOf(notebook.id),
                    contentColor = LETTERING,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Box(Modifier.padding(Space.small), contentAlignment = Alignment.Center) {
                        Text(
                            notebook.name,
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private val Reason.words
    get() =
        when (this) {
            Reason.MISTAKE -> R.string.dashboard_why_mistake
            Reason.SLIPPED -> R.string.dashboard_why_slipped
            Reason.STALE -> R.string.dashboard_why_stale
            Reason.SEEMS_HARD -> R.string.dashboard_why_hard
            Reason.NOT_YET_SHOWN -> R.string.dashboard_why_not_shown
            Reason.NEEDED_BY_OTHER -> R.string.dashboard_why_needed
            Reason.EXAM -> R.string.dashboard_why_exam
        }

private val MasteryState.words
    get() =
        when (this) {
            MasteryState.NOT_ENCOUNTERED, MasteryState.ENCOUNTERED, MasteryState.STUDIED -> R.string.dashboard_state_started
            MasteryState.PRACTISED_WITH_HELP -> R.string.dashboard_state_practised
            MasteryState.DEMONSTRATED, MasteryState.DEMONSTRATED_NEW_CONTEXT -> R.string.dashboard_state_shown
            MasteryState.NEEDS_REVISION -> R.string.dashboard_state_revise
        }
