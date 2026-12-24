package com.gru.app.feature.reader

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Asks which notebook, or the name of a new one. */
@Composable
internal fun SaveDialog(notes: ReaderNotes) {
    val context = LocalContext.current
    val resources = LocalResources.current
    LaunchedEffect(notes) {
        notes.saved.collect { Toast.makeText(context, resources.getString(R.string.save_done, it), Toast.LENGTH_SHORT).show() }
    }
    val pending by notes.pending.collectAsStateWithLifecycle()
    if (pending == null) return
    val notebooks by notes.shelf.collectAsStateWithLifecycle(emptyList())
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = notes::cancel,
        title = { Text(stringResource(R.string.save_to_notebook)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                notebooks.forEach { notebook -> TextButton(onClick = { notes.saveTo(notebook) }) { Text(notebook.name) } }
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.save_new_name)) }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { notes.saveToNew(name) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.save_new))
            }
        },
        dismissButton = { TextButton(onClick = notes::cancel) { Text(stringResource(R.string.mark_cancel)) } },
    )
}
