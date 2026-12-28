package com.gru.app.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The main action: filled, with the app's moderate corners. */
@Composable
fun GruButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    Button(onClick, modifier, enabled, shape = MaterialTheme.shapes.small, content = content)
}

/** A second action: only an edge, with the same corners. */
@Composable
fun GruOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    // Material's own are grey on a faint edge here, which reads as switched off.
    val edge = MaterialTheme.colorScheme.outline
    OutlinedButton(
        onClick,
        modifier,
        enabled,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        border = BorderStroke(1.dp, if (enabled) edge else MaterialTheme.colorScheme.outlineVariant),
        content = content,
    )
}
