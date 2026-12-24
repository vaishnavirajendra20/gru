package com.gru.app

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

private const val MINUTE = 60_000L

/** After [minutes] with the app in front, says that a break may help. It counts nothing else and keeps no record. */
@Composable
fun BreakReminder(minutes: Int) {
    var studied by rememberSaveable(minutes) { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(minutes, owner) {
        if (minutes <= 0) return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(MINUTE)
                studied++
            }
        }
    }
    if (minutes <= 0 || studied < minutes) return
    AlertDialog(
        onDismissRequest = { studied = 0 },
        title = { Text(stringResource(R.string.break_title)) },
        text = { Text(pluralStringResource(R.plurals.break_text, studied, studied)) },
        confirmButton = { TextButton(onClick = { studied = 0 }) { Text(stringResource(R.string.break_ok)) } },
    )
}
