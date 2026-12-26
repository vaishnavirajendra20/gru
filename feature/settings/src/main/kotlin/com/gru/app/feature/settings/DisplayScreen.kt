package com.gru.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private val BREAKS = listOf(0, 20, 30, 45)

/** The settings: how the app looks and reads, and the way to the models. */
@Composable
fun DisplayScreen(
    prefs: DisplayPrefs,
    onChange: (DisplayPrefs) -> Unit,
    onModels: () -> Unit,
    onBack: () -> Unit,
    onMemory: () -> Unit,
    onBackup: () -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.display_back)) }
            Heading(R.string.display_title)
            OutlinedButton(onClick = onModels) { Text(stringResource(R.string.display_models)) }
            OutlinedButton(onClick = onMemory) { Text(stringResource(R.string.display_memory)) }
            OutlinedButton(onClick = onBackup) { Text(stringResource(R.string.display_backup)) }
            Text(stringResource(R.string.display_theme), style = MaterialTheme.typography.titleMedium)
            Choices(Theme.entries, prefs.theme, { onChange(prefs.copy(theme = it)) }) { themeName(it) }
            Toggle(R.string.display_contrast, R.string.display_contrast_note, prefs.highContrast) {
                onChange(prefs.copy(highContrast = it))
            }
            Toggle(R.string.display_spacing, R.string.display_spacing_note, prefs.widerSpacing) {
                onChange(prefs.copy(widerSpacing = it))
            }
            Toggle(R.string.display_font, R.string.display_font_note, prefs.dyslexiaFont) {
                onChange(prefs.copy(dyslexiaFont = it))
            }
            Toggle(R.string.display_calm, R.string.display_calm_note, prefs.calm) { onChange(prefs.copy(calm = it)) }
            Text(stringResource(R.string.display_break), style = MaterialTheme.typography.titleMedium)
            Choices(BREAKS, prefs.breakMinutes, { onChange(prefs.copy(breakMinutes = it)) }) {
                if (it == 0) stringResource(R.string.display_break_never) else pluralStringResource(R.plurals.display_break_minutes, it, it)
            }
            Text(stringResource(R.string.display_system), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Heading(title: Int) {
    Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
}

@Composable
private fun themeName(theme: Theme): String =
    stringResource(
        when (theme) {
            Theme.SYSTEM -> R.string.display_theme_system
            Theme.LIGHT -> R.string.display_theme_light
            Theme.DARK -> R.string.display_theme_dark
        },
    )

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choices(
    all: List<T>,
    chosen: T,
    onChoose: (T) -> Unit,
    name: @Composable (T) -> String,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        all.forEach { FilterChip(it == chosen, { onChoose(it) }, { Text(name(it)) }) }
    }
}

/** The whole row is the switch, so that it is easy to hit and is read out as one control. */
@Composable
private fun Toggle(
    title: Int,
    note: Int,
    on: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(note), style = MaterialTheme.typography.bodySmall)
        }
        Switch(on, onCheckedChange = null)
    }
}
