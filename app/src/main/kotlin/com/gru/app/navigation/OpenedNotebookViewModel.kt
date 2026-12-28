package com.gru.app.navigation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.gru.app.core.model.OpenedNotebooks
import com.gru.app.feature.notebook.NOTEBOOK_ID
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Notes that a notebook was opened, by whichever way it was reached. */
@HiltViewModel
class OpenedNotebookViewModel
    @Inject
    constructor(
        saved: SavedStateHandle,
        opened: OpenedNotebooks,
    ) : ViewModel() {
        init {
            saved.get<String>(NOTEBOOK_ID)?.let(opened::opened)
        }
    }
