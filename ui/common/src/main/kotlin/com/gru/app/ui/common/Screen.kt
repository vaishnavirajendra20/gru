package com.gru.app.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private val READABLE = 840.dp

/** Keeps a column of text and controls to a width that is comfortable to read, in the middle of a wide screen. */
fun Modifier.readableWidth(): Modifier =
    fillMaxWidth()
        .wrapContentWidth(Alignment.CenterHorizontally)
        .widthIn(max = READABLE)
        .fillMaxWidth()

/** The top of a screen: the way back, where there is one, then its name and a line about it. */
@Composable
fun ScreenHeader(
    title: String,
    back: String,
    onBack: (() -> Unit)?,
    subtitle: String? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.small)) {
        onBack?.let { TextButton(onClick = it) { Text(back) } }
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
        subtitle?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
