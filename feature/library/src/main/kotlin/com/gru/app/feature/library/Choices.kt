package com.gru.app.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.gru.app.ui.common.GruOutlinedButton

/** A button naming the present choice, with a menu of the others. */
@Composable
internal fun <T> Choice(
    label: String,
    value: T,
    options: List<T>,
    name: @Composable (T) -> String,
    onChoose: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        GruOutlinedButton(onClick = { open = true }) { Text(stringResource(R.string.library_choice, label, name(value))) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(name(option)) },
                    onClick = {
                        open = false
                        onChoose(option)
                    },
                )
            }
        }
    }
}
