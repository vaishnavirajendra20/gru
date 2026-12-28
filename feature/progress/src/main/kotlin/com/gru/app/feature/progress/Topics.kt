package com.gru.app.feature.progress

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gru.app.core.learning.ConceptGraph
import com.gru.app.core.learning.Mastery
import com.gru.app.core.learning.MasteryState
import com.gru.app.core.learning.RIGHT
import com.gru.app.core.learning.Topic
import com.gru.app.core.model.ConceptLink
import com.gru.app.core.model.EvidenceSource
import com.gru.app.core.model.Origin
import com.gru.app.ui.common.LocalStatusColors
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.SureButton
import java.text.DateFormat
import java.util.Date

private const val MOST_SHOWN = 10

/** What this topic needs first, saying who says so, each of which the student can take away or add to. */
@Composable
private fun Needs(
    conceptId: String,
    graph: ConceptGraph,
    names: Map<String, String>,
    actions: TopicActions,
) {
    graph.prerequisites(conceptId).filter { it.from in names }.forEach { link ->
        val said =
            when (link.origin) {
                Origin.SOURCE -> R.string.progress_need_file
                Origin.AI_INFERENCE -> R.string.progress_need_guess
                Origin.STUDENT -> R.string.progress_need_you
            }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(said, names.getValue(link.from)), Modifier.weight(1f))
            TextButton(onClick = { actions.unlink(link) }) { Text(stringResource(R.string.progress_need_wrong)) }
        }
    }
    var choosing by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { choosing = true }) { Text(stringResource(R.string.progress_need_add)) }
        DropdownMenu(choosing, onDismissRequest = { choosing = false }) {
            names.filterKeys { it != conceptId && !graph.wouldLoop(it, conceptId) }.forEach { (id, name) ->
                DropdownMenuItem({ Text(name) }, onClick = {
                    actions.addNeed(id, conceptId)
                    choosing = false
                })
            }
        }
    }
}

/** Each thing the state and the counts rest on (T10.10.1). */
@Composable
private fun Behind(topic: Topic) {
    var open by remember(topic.concept.id) { mutableStateOf(false) }
    TextButton(onClick = { open = !open }) { Text(stringResource(R.string.progress_behind)) }
    if (!open) return
    topic.evidence.sortedByDescending { it.at }.take(MOST_SHOWN).forEach { row ->
        val what =
            when (row.source) {
                EvidenceSource.READ -> R.string.behind_read
                EvidenceSource.ASKED -> R.string.behind_asked
                EvidenceSource.CARD -> R.string.behind_card
                EvidenceSource.TUTOR -> R.string.behind_tutor
                EvidenceSource.TEST -> R.string.behind_test
            }
        val outcome =
            row.share?.let {
                when {
                    it >= RIGHT -> R.string.behind_right
                    it > 0f -> R.string.behind_partly
                    else -> R.string.behind_wrong
                }
            }
        val parts =
            listOfNotNull(
                DateFormat.getDateInstance().format(Date(row.at)),
                stringResource(what),
                outcome?.let { stringResource(it) },
                stringResource(R.string.behind_helped).takeIf { row.helped },
            )
        Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
    }
}

/** One topic with what was seen about it, in counts the student can check. */
@Composable
internal fun TopicCard(
    topic: Topic,
    graph: ConceptGraph,
    names: Map<String, String>,
    actions: TopicActions,
) {
    Panel {
        Text(topic.concept.name, style = MaterialTheme.typography.titleMedium)
        Stage(topic.mastery)
        Text(seen(topic), style = MaterialTheme.typography.bodyMedium)
        if (topic.seemsHard) {
            Text(stringResource(R.string.progress_seems_hard), color = MaterialTheme.colorScheme.error)
        }
        Behind(topic)
        Needs(topic.concept.id, graph, names, actions)
        SureButton(stringResource(R.string.progress_forget)) { actions.forget(topic.concept.id) }
    }
}

@Composable
private fun seen(topic: Topic): String {
    val parts =
        listOfNotNull(
            stringResource(R.string.progress_read).takeIf { topic.read > 0 },
            topic.asked.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.progress_asked, it, it) },
            topic.answered.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.progress_answered, it, it) },
            topic.right.takeIf { topic.answered > 0 }?.let { stringResource(R.string.progress_right, it, topic.rightAlone) },
        )
    return parts.joinToString(" · ")
}

/** The state as a tinted label: the words say which it is, the tint only helps the eye find the same kind again. */
@Composable
private fun Stage(mastery: Mastery) {
    val colors = MaterialTheme.colorScheme
    val status = LocalStatusColors.current
    // Green for shown, amber for due again, blue for being learnt.
    val tint =
        when (mastery.state) {
            MasteryState.DEMONSTRATED, MasteryState.DEMONSTRATED_NEW_CONTEXT -> status.successContainer
            MasteryState.NEEDS_REVISION -> colors.tertiaryContainer
            MasteryState.PRACTISED_WITH_HELP -> colors.secondaryContainer
            MasteryState.NOT_ENCOUNTERED, MasteryState.ENCOUNTERED, MasteryState.STUDIED -> colors.surfaceContainerHighest
        }
    val words =
        when (tint) {
            status.successContainer -> status.onSuccessContainer
            colors.tertiaryContainer -> colors.onTertiaryContainer
            colors.secondaryContainer -> colors.onSecondaryContainer
            else -> colors.onSurface
        }
    Surface(color = tint, contentColor = words, shape = MaterialTheme.shapes.small) {
        Text(
            state(mastery),
            Modifier.padding(horizontal = Space.small, vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** Where the topic stands, with the rule that put it there. */
@Composable
private fun state(mastery: Mastery): String =
    stringResource(
        when (mastery.state) {
            MasteryState.NOT_ENCOUNTERED -> {
                R.string.progress_state_none
            }

            MasteryState.ENCOUNTERED -> {
                R.string.progress_state_encountered
            }

            MasteryState.STUDIED -> {
                R.string.progress_state_studied
            }

            // Right without help here can only be a pick from choices, which alone does not show it.
            MasteryState.PRACTISED_WITH_HELP -> {
                if (mastery.alone > 0) R.string.progress_state_picked else R.string.progress_state_helped
            }

            MasteryState.DEMONSTRATED -> {
                R.string.progress_state_alone
            }

            MasteryState.DEMONSTRATED_NEW_CONTEXT -> {
                R.string.progress_state_new_context
            }

            MasteryState.NEEDS_REVISION -> {
                if (mastery.slipped) R.string.progress_state_slipped else R.string.progress_state_stale
            }
        },
    )
