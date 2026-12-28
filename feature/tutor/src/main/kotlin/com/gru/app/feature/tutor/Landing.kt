package com.gru.app.feature.tutor

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gru.app.ui.common.GruCard
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.StudyCard

private const val RECENT = 3

/** Somewhere to start from. Choosing one only puts it in the box, to be changed or sent. */
private enum class Starter(
    @param:StringRes val subject: Int,
    @param:StringRes val question: Int,
) {
    MATHS(R.string.ask_subject_maths, R.string.ask_start_maths),
    PHYSICS(R.string.ask_subject_physics, R.string.ask_start_physics),
    CHEMISTRY(R.string.ask_subject_chemistry, R.string.ask_start_chemistry),
}

/** What is shown before anything has been said: a few ways to begin, and the latest conversations. */
@Composable
internal fun Landing(
    state: AskState,
    onSuggest: (String) -> Unit,
    onOpen: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.medium)) {
        Text(stringResource(R.string.ask_welcome), style = MaterialTheme.typography.titleLarge)
        Starter.entries.forEach { starter ->
            val question = stringResource(starter.question)
            GruCard(Modifier.fillMaxWidth(), onClick = { onSuggest(question) }) {
                Column(Modifier.padding(Space.medium)) {
                    Text(stringResource(starter.subject), style = MaterialTheme.typography.labelLarge)
                    Text(question)
                }
            }
        }
        val recent = state.conversations.take(RECENT)
        if (recent.isNotEmpty()) {
            StudyCard(stringResource(R.string.ask_recent), quiet = true) {
                recent.forEach { conversation ->
                    TextButton(onClick = { onOpen(conversation.id) }) { Text(conversation.title) }
                }
            }
        }
    }
}
