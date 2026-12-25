package com.gru.app.feature.reader

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.gru.app.core.retrieval.GroundedResult

private val NUMERIC = Regex("""\d\s*[-+*/×÷=^]|[=^]\s*-?\d""")

/** Whether [text] makes a claim with numbers in it, which the reader should know is unchecked (plan T6.7.1). */
internal fun hasNumbers(text: String) = NUMERIC.containsMatchIn(text)

@Composable
internal fun NotChecked() {
    Text(stringResource(R.string.chat_not_checked), style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun Checked(answer: String) {
    Text(stringResource(R.string.chat_calculated), style = MaterialTheme.typography.labelMedium)
    Text(stringResource(R.string.chat_answer_is, answer), style = MaterialTheme.typography.titleMedium)
}

@Composable
internal fun Calculated(result: GroundedResult.Calculated) {
    if (result.byModel) {
        Text(stringResource(R.string.chat_read_as, result.reading))
        Text(stringResource(R.string.chat_answer_is, result.answer), style = MaterialTheme.typography.titleMedium)
    } else {
        Checked(result.answer)
        Text(stringResource(R.string.chat_calculation_run, result.reading), style = MaterialTheme.typography.bodySmall)
    }
}
