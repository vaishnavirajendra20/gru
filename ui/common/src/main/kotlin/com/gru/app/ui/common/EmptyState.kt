package com.gru.app.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** What a place says when there is nothing in it yet. */
@Composable
fun EmptyState(message: String) {
    GruCard(Modifier.fillMaxWidth()) {
        Text(
            message,
            Modifier.padding(Space.large),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
