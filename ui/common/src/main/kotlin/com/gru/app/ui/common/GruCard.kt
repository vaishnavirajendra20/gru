package com.gru.app.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The app's card: a plain surface with a fine edge and very little shadow. */
@Composable
fun GruCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CardDefaults.cardColors(containerColor = color, contentColor = contentColorFor(color))
    val edge = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    val raised = CardDefaults.cardElevation(defaultElevation = 1.dp, hoveredElevation = 3.dp)
    if (onClick == null) {
        Card(modifier, colors = colors, elevation = raised, border = edge, content = content)
    } else {
        Card(onClick, modifier, colors = colors, elevation = raised, border = edge, content = content)
    }
}
