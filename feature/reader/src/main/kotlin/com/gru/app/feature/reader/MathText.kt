package com.gru.app.feature.reader

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.gru.app.core.equations.EquationView
import com.gru.app.core.model.Latex
import com.gru.app.core.model.MathPart
import kotlinx.coroutines.launch

private const val FIRST_HEIGHT = 48

/** An answer that may hold LaTeX: equations on their own line are drawn, those in a sentence written in symbols. */
@Composable
internal fun MathText(text: String) {
    val parts = remember(text) { Latex.parts(text) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        parts.forEach { part ->
            when (part) {
                is MathPart.Words -> SelectionContainer { Text(part.text) }
                is MathPart.Equation -> Equation(part.latex)
            }
        }
    }
}

/** One displayed equation, read aloud in words and copied as LaTeX. */
@Composable
private fun Equation(latex: String) {
    val colour = LocalContentColor.current.toArgb()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var height by remember(latex) { mutableIntStateOf(FIRST_HEIGHT) }
    var broken by remember(latex) { mutableStateOf(false) }
    val said = remember(latex) { Latex.spoken(latex) }
    if (broken) {
        // Still readable when it cannot be drawn.
        SelectionContainer { Text(Latex.symbols(latex)) }
    } else {
        AndroidView(
            factory = { context ->
                EquationView(context) { drawn -> if (drawn == null) broken = true else height = drawn }
            },
            update = { it.show(latex, colour) },
            modifier = Modifier.fillMaxWidth().height(height.dp).clearAndSetSemantics { contentDescription = said },
        )
    }
    TextButton(onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("LaTeX", latex))) } }) {
        Text(stringResource(R.string.equation_copy))
    }
}
