package com.gru.app.feature.diagram

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.diagram.DiagramStore
import com.gru.app.core.model.Diagram
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream
import javax.inject.Inject

const val DIAGRAM_ID = "diagramId"

data class OpenDiagram(
    val diagram: Diagram? = null,
    val picked: String? = null,
    val message: Int? = null,
)

@HiltViewModel
class DiagramViewModel
    @Inject
    constructor(
        saved: SavedStateHandle,
        private val store: DiagramStore,
        private val notebooks: DiagramNotebooks,
        private val dispatchers: DispatcherProvider,
    ) : ViewModel() {
        private val id: String = requireNotNull(saved[DIAGRAM_ID])
        private val current = MutableStateFlow(OpenDiagram())
        val state: StateFlow<OpenDiagram> = current.asStateFlow()

        init {
            viewModelScope.launch {
                val diagram = withContext(dispatchers.io) { store.load(id) }
                current.update { it.copy(diagram = diagram) }
            }
        }

        fun pick(node: String?) = current.update { it.copy(picked = node, message = null) }

        fun change(work: (Diagram) -> Diagram) {
            val before = current.value.diagram ?: return
            val after = work(before)
            current.update { it.copy(diagram = after) }
            viewModelScope.launch {
                withContext(dispatchers.io) { store.save(after.copy(updatedAtEpochMs = System.currentTimeMillis())) }
            }
        }

        /** Writes a copy where the student chose. */
        fun export(
            open: () -> OutputStream?,
            write: (OutputStream) -> Unit,
        ) {
            viewModelScope.launch {
                val done =
                    withContext(dispatchers.io) { runCatching { open()?.use(write) != null }.getOrDefault(false) }
                current.update { it.copy(message = if (done) R.string.diagram_saved else R.string.diagram_not_saved) }
            }
        }

        /** Puts a picture of the diagram at the end of a notebook, apart from what the student wrote there. */
        fun keep(
            notebookId: String,
            picture: ByteArray,
        ) {
            viewModelScope.launch {
                val done = withContext(dispatchers.io) { notebooks.put(notebookId, picture) }
                current.update { it.copy(message = if (done) R.string.diagram_saved else R.string.diagram_not_saved) }
            }
        }

        fun notebooks() = notebooks.all()
    }
