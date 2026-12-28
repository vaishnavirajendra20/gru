package com.gru.app.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** A titled card. A [quiet] one is only outlined, for what matters less than what is around it. */
@Composable
fun StudyCard(
    title: String,
    modifier: Modifier = Modifier,
    quiet: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val inside: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.padding(Space.medium), verticalArrangement = Arrangement.spacedBy(Space.small)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
    if (quiet) {
        OutlinedCard(modifier.fillMaxWidth(), content = inside)
    } else {
        Card(modifier.fillMaxWidth(), content = inside)
    }
}
