package com.gru.app.feature.tutor

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.gru.app.core.verification.MathExtractor
import com.gru.app.core.verification.ToolRunner

private val NUMERIC = Regex("""\d\s*[-+*/×÷=^]|[=^]\s*-?\d""")
private val runner = ToolRunner()

/**
 * Under a reply of the plain tutor (plan T6.7.1): if [question] is a calculation, the application's own answer to it;
 * and whenever the reply has numbers in it, that those words are not checked.
 */
@Composable
internal fun Checks(
    question: String,
    reply: String,
) {
    val calculated =
        remember(question) {
            MathExtractor
                .find(question)
                ?.let(runner::run)
                ?.takeIf { it.verified }
                ?.result
        }
    calculated?.let { Text(stringResource(R.string.ask_calculated, it), style = MaterialTheme.typography.titleSmall) }
    if (NUMERIC.containsMatchIn(reply)) Text(stringResource(R.string.ask_not_checked), style = MaterialTheme.typography.bodySmall)
}
