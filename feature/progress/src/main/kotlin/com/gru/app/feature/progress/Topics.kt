package com.gru.app.feature.progress

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.gru.app.core.learning.Mastery
import com.gru.app.core.learning.MasteryState
import com.gru.app.core.learning.Topic

/** One topic with what was seen about it, in counts the student can check. */
@Composable
internal fun TopicCard(
    topic: Topic,
    onForget: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(topic.concept.name, style = MaterialTheme.typography.titleMedium)
        Text(state(topic.mastery), style = MaterialTheme.typography.labelLarge)
        Text(seen(topic), style = MaterialTheme.typography.bodyMedium)
        if (topic.seemsHard) {
            Text(stringResource(R.string.progress_seems_hard), color = MaterialTheme.colorScheme.error)
        }
        TextButton(onClick = onForget) { Text(stringResource(R.string.progress_forget)) }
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

/** Where the topic stands, with the rule that put it there. */
@Composable
private fun state(mastery: Mastery): String =
    stringResource(
        when (mastery.state) {
            MasteryState.NOT_ENCOUNTERED -> R.string.progress_state_none
            MasteryState.ENCOUNTERED -> R.string.progress_state_encountered
            MasteryState.STUDIED -> R.string.progress_state_studied
            MasteryState.PRACTISED_WITH_HELP -> R.string.progress_state_helped
            MasteryState.DEMONSTRATED -> R.string.progress_state_alone
            MasteryState.DEMONSTRATED_NEW_CONTEXT -> R.string.progress_state_new_context
            MasteryState.NEEDS_REVISION -> if (mastery.slipped) R.string.progress_state_slipped else R.string.progress_state_stale
        },
    )
