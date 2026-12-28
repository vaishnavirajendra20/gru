package com.gru.app.feature.settings

import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.ui.common.GruButton
import com.gru.app.ui.common.GruOutlinedButton
import com.gru.app.ui.common.ScreenHeader
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.readableWidth

private const val FILE_NAME = "gru-backup.grubackup"

/** [onRestart] closes the app and opens it again, which puts a restore in place. */
@Composable
fun BackupScreen(
    onBack: () -> Unit,
    onRestart: () -> Unit,
    model: BackupViewModel = hiltViewModel(),
) {
    val state by model.state.collectAsStateWithLifecycle()
    // Not saved over a restart of the screen: a passphrase stays in memory only.
    val typed = rememberTextFieldState()
    val again = rememberTextFieldState()
    val activity = LocalActivity.current
    DisposableEffect(model) {
        model.shown()
        onDispose { if (activity?.isChangingConfigurations != true) model.leave() }
    }
    var asking by remember { mutableStateOf(false) }
    val save =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            if (uri != null) model.save(uri, typed.text.toString())
        }
    val open =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) model.restore(uri, typed.text.toString())
        }
    val busy = state == BackupState.Working

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(Space.medium)
                .readableWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ScreenHeader(
                stringResource(R.string.backup_title),
                stringResource(R.string.backup_back),
                onBack,
                stringResource(R.string.backup_note),
            )
            Actions(
                typed,
                again,
                !busy,
                onSave = { save.launch(FILE_NAME) },
                onRestore = { asking = true },
            )
            Outcome(state) {
                model.restarting()
                onRestart()
            }
        }
    }
    if (asking) {
        ConfirmReplace(onDismiss = { asking = false }) {
            asking = false
            open.launch(arrayOf("*/*"))
        }
    }
}

/** A restore replaces what is here, so it is said before a file is even chosen. */
@Composable
private fun ConfirmReplace(
    onDismiss: () -> Unit,
    onChoose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_replace_title)) },
        text = { Text(stringResource(R.string.backup_replace_note)) },
        confirmButton = { TextButton(onClick = onChoose) { Text(stringResource(R.string.backup_choose)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.backup_cancel)) } },
    )
}

@Composable
private fun Actions(
    typed: TextFieldState,
    again: TextFieldState,
    enabled: Boolean,
    onSave: () -> Unit,
    onRestore: () -> Unit,
) {
    val focus = LocalFocusManager.current
    Text(stringResource(R.string.backup_make), style = MaterialTheme.typography.titleMedium)
    OutlinedSecureTextField(
        typed,
        Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.backup_passphrase)) },
        supportingText = { Text(stringResource(R.string.backup_passphrase_note)) },
    )
    val differs = typed.text.toString() != again.text.toString()
    if (typed.text.isNotEmpty()) {
        OutlinedSecureTextField(
            again,
            Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.backup_passphrase_again)) },
            isError = differs && again.text.isNotEmpty(),
        )
    }
    // The keyboard is put away first, or it would hide what happens next.
    GruButton(
        onClick = {
            focus.clearFocus()
            onSave()
        },
        // A mistyped passphrase would lock the backup for good.
        enabled = enabled && (typed.text.isEmpty() || !differs),
    ) { Text(stringResource(R.string.backup_save)) }
    HorizontalDivider()
    Text(stringResource(R.string.backup_bring), style = MaterialTheme.typography.titleMedium)
    GruOutlinedButton(
        onClick = {
            focus.clearFocus()
            onRestore()
        },
        enabled = enabled,
    ) { Text(stringResource(R.string.backup_restore)) }
}

@Composable
private fun Outcome(
    state: BackupState,
    onRestart: () -> Unit,
) {
    val announced = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    when (state) {
        BackupState.Idle -> {}

        BackupState.Working -> {
            Text(stringResource(R.string.backup_working), announced)
        }

        is BackupState.Saved -> {
            val count = state.record.files
            Text(pluralStringResource(R.plurals.backup_saved, count, count), announced)
        }

        is BackupState.Ready -> {
            Text(stringResource(R.string.backup_ready), announced)
            Text(stringResource(R.string.backup_leave_cancels))
            GruButton(onClick = onRestart) { Text(stringResource(R.string.backup_restart)) }
        }

        is BackupState.Failed -> {
            Text(stringResource(state.message), announced, color = MaterialTheme.colorScheme.error)
        }
    }
}
