package com.gru.app.feature.testbook

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.gru.app.core.assessment.AnswerInput
import com.gru.app.core.assessment.InputMethod
import com.gru.app.core.assessment.TestSession
import com.gru.app.core.assessment.asAsked
import com.gru.app.core.model.Question
import com.gru.app.core.model.QuestionType
import com.gru.app.ui.common.CountsAsStudy
import com.gru.app.ui.common.GruButton
import com.gru.app.ui.common.Mono
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.SureButton
import com.gru.app.ui.common.readableWidth

/** What a keyboard makes awkward to type in maths and science. */
private val SYMBOLS = listOf("×", "÷", "²", "³", "√", "π", "^", "→", "Δ", "θ", "λ", "μ", "Ω", "°")
private const val SECONDS_PER_MINUTE = 60
private const val MILLIS_PER_SECOND = 1000
private const val DOUBLE_TAP_MILLIS = 500

/** One question at a time, with the key withheld until submission unless the mode lets it be asked for. */
@Composable
fun TakeTestScreen(
    session: TestSession,
    millisLeft: Long?,
    viewModel: TakeTestViewModel,
    onLeave: () -> Unit,
) {
    var at by rememberSaveable { mutableIntStateOf(0) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var askedAt by remember { mutableLongStateOf(0L) }
    CountsAsStudy()
    val questions = session.paper.questions
    val question = questions[at.coerceIn(questions.indices)]
    val move = { to: Int ->
        at = to
        confirming = false
        viewModel.showing()
    }
    ExamWindow(session.assistance.watched && !session.submitted, viewModel::note)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(Space.medium)
                .readableWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Leave(timed = millisLeft != null && !session.submitted, onLeave)
                millisLeft?.let { Clock(it) }
            }
            Text(stringResource(R.string.test_question_of, at + 1, questions.size), style = MaterialTheme.typography.labelLarge)
            QuestionMap(questions.map { !session.answer(it.id).blank }, at, move)
            Fewer(session)
            QuestionSheet(if (session.mayShowKey(question.id)) question else question.asAsked())
            Answer(session, question, viewModel)
            if (session.mayShowKey(question.id)) {
                Text(stringResource(R.string.test_key, question.answerKey))
            } else if (session.assistance.reveal) {
                TextButton(onClick = { viewModel.reveal(question.id) }) { Text(stringResource(R.string.test_reveal)) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { move(at - 1) }, enabled = at > 0) { Text(stringResource(R.string.test_previous)) }
                TextButton(onClick = { move(at + 1) }, enabled = at < questions.lastIndex) { Text(stringResource(R.string.test_next)) }
                GruButton(onClick = {
                    val now = SystemClock.elapsedRealtime()
                    if (!confirming) {
                        confirming = true
                        askedAt = now
                    } else if (now - askedAt > DOUBLE_TAP_MILLIS) {
                        viewModel.submit()
                    }
                }) {
                    Text(stringResource(if (confirming) R.string.test_submit_sure else R.string.test_submit))
                }
            }
            if (confirming) {
                val blank = questions.count { session.answer(it.id).blank }
                Text(stringResource(R.string.test_unanswered, blank))
            }
            if (session.assistance.watched) Text(stringResource(R.string.test_watched), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** The question on a sheet of its own, so that it is the first thing seen. */
@Composable
private fun QuestionSheet(question: Question) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(Modifier.padding(Space.medium)) { Asked(question) }
    }
}

@Composable
private fun Leave(
    timed: Boolean,
    onLeave: () -> Unit,
) {
    if (timed) {
        // The clock does not stop for leaving, so leaving takes a second tap.
        SureButton(stringResource(R.string.test_leave_timed), onSure = onLeave)
    } else {
        TextButton(onClick = onLeave) { Text(stringResource(R.string.test_back)) }
    }
}

/** Says so when the pages could not give as many questions as were asked for. */
@Composable
private fun Fewer(session: TestSession) {
    val wanted = session.paper.config.questionCount
    val made = session.paper.questions.size
    if (session.paper.config.paperId == null && made < wanted) {
        Text(pluralStringResource(R.plurals.test_fewer, wanted, made, wanted), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Clock(millis: Long) {
    val seconds = (millis / MILLIS_PER_SECOND).toInt()
    Text(
        stringResource(R.string.test_time_left, seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE),
        Modifier.padding(top = 12.dp),
        style = MaterialTheme.typography.titleMedium.copy(fontFamily = Mono),
    )
}

@Composable
private fun Asked(question: Question) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(question.text, style = MaterialTheme.typography.titleLarge)
        if (question.extension) Text(stringResource(R.string.test_extension), style = MaterialTheme.typography.bodySmall)
        if (question.rubric.marks > 0) {
            Text(stringResource(R.string.test_marks, question.rubric.marks), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Answer(
    session: TestSession,
    question: Question,
    viewModel: TakeTestViewModel,
) {
    val answer = session.answer(question.id)
    question.options.forEachIndexed { index, option ->
        val chosen = answer.choice == index
        Surface(
            selected = chosen,
            onClick = { viewModel.enter(question, AnswerInput(InputMethod.CHOICE, choice = index)) },
            modifier = Modifier.fillMaxWidth().semantics { role = Role.RadioButton },
            shape = MaterialTheme.shapes.medium,
            color = if (chosen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
            border = BorderStroke(if (chosen) 2.dp else 1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Row(Modifier.padding(Space.medium), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = chosen, onClick = null)
                Text(option, Modifier.padding(start = Space.small), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    // A statement judged true or false also asks for the reason, in words.
    if (question.options.isEmpty() || question.type == QuestionType.TRUE_FALSE) {
        Typed(question.id, answer.text) { viewModel.enter(question, AnswerInput(InputMethod.TYPED, it)) }
    }
}

@Composable
private fun Typed(
    key: String,
    saved: String,
    onText: (String) -> Unit,
) {
    var value by rememberSaveable(key, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(saved, TextRange(saved.length)))
    }
    val write = { next: TextFieldValue ->
        val changed = next.text != value.text
        value = next
        if (changed) onText(next.text)
    }
    OutlinedTextField(value, write, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.test_your_answer)) }, minLines = 3)
    FlowRow {
        SYMBOLS.forEach { symbol ->
            TextButton(onClick = {
                val start = value.selection.min
                val text = value.text.replaceRange(start, value.selection.max, symbol)
                write(TextFieldValue(text, TextRange(start + symbol.length)))
            }) { Text(symbol) }
        }
    }
}
