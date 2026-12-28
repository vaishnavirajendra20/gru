package com.gru.app.feature.testbook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gru.app.core.model.Question
import com.gru.app.core.model.TestAttempt
import com.gru.app.core.model.TestPaper
import com.gru.app.ui.common.ScreenHeader
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.readableWidth

/** Each question with what was written, what was wrong or missing, and only then the marks, which can be hidden. */
@Composable
fun ResultScreen(
    test: TestPaper,
    attempt: TestAttempt,
    onBack: () -> Unit,
) {
    var marksShown by rememberSaveable { mutableStateOf(true) }
    val events = stringArrayResource(R.array.test_events)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            Modifier.safeDrawingPadding().padding(horizontal = Space.medium).readableWidth(),
            contentPadding = PaddingValues(bottom = Space.large),
            verticalArrangement = Arrangement.spacedBy(Space.medium),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.small)) {
                    ScreenHeader(test.title, stringResource(R.string.test_back), onBack)
                    Score(attempt, marksShown) { marksShown = !marksShown }
                    if (attempt.flags.isNotEmpty()) {
                        Text(stringResource(R.string.test_noticed, attempt.flags.joinToString { events[it.event.ordinal] }))
                    }
                }
            }
            itemsIndexed(test.questions, key = { _, question -> question.id }) { index, question ->
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Box(Modifier.padding(Space.medium)) { Marked(index + 1, question, attempt, marksShown) }
                }
            }
        }
    }
}

/** The total, which can be hidden. It is stated plainly, with nothing said about whether it is good or bad. */
@Composable
private fun Score(
    attempt: TestAttempt,
    shown: Boolean,
    onToggle: () -> Unit,
) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(Space.large), verticalArrangement = Arrangement.spacedBy(Space.small)) {
            if (shown && attempt.outOf > 0) {
                Text(
                    stringResource(R.string.test_total, attempt.marks, attempt.outOf),
                    style = MaterialTheme.typography.headlineSmall,
                )
                LinearProgressIndicator({ attempt.marks.toFloat() / attempt.outOf }, Modifier.fillMaxWidth())
            } else if (shown) {
                Text(stringResource(R.string.test_nothing_marked))
            }
            TextButton(
                onClick = onToggle,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
            ) {
                Text(stringResource(if (shown) R.string.test_hide_marks else R.string.test_show_marks))
            }
        }
    }
}

@Composable
private fun Marked(
    number: Int,
    question: Question,
    attempt: TestAttempt,
    marksShown: Boolean,
) {
    val answer = attempt.answers.firstOrNull { it.questionId == question.id }
    val marking = attempt.evaluations.firstOrNull { it.questionId == question.id }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$number. ${question.text}", style = MaterialTheme.typography.titleMedium)
        if (question.extension) Text(stringResource(R.string.test_extension), style = MaterialTheme.typography.bodySmall)
        val said = listOfNotNull(answer?.choice?.let(question.options::getOrNull), answer?.text?.takeIf { it.isNotBlank() })
        Text(stringResource(R.string.test_you_wrote, said.joinToString(". ").ifEmpty { "-" }))
        if (answer?.revealed == true) Text(stringResource(R.string.test_was_revealed), style = MaterialTheme.typography.bodySmall)
        marking?.let { Text(it.feedback) }
        if (question.answerKey.isNotEmpty()) Text(stringResource(R.string.test_key, question.answerKey))
        if (marksShown && marking != null && marking.outOf > 0) {
            Text(stringResource(R.string.test_total, marking.marks, marking.outOf), style = MaterialTheme.typography.labelLarge)
        }
    }
}
