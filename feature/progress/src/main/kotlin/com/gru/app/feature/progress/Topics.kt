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
import com.gru.app.core.learning.Topic

/** One topic with what was seen about it, in counts the student can check. */
@Composable
internal fun TopicCard(
    topic: Topic,
    onForget: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(topic.concept.name, style = MaterialTheme.typography.titleMedium)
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
