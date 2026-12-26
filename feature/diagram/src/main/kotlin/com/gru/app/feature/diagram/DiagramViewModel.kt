package com.gru.app.feature.diagram

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.diagram.DiagramStore
import com.gru.app.core.diagram.History
import com.gru.app.core.model.Diagram
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.OutputStream
import javax.inject.Inject

const val DIAGRAM_ID = "diagramId"

data class OpenDiagram(
    val diagram: Diagram? = null,
    val picked: String? = null,
    val message: Int? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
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

        private val history = History()

        fun pick(node: String?) = current.update { it.copy(picked = node, message = null) }

        /** Makes a change and saves it; [work] gives null for one that would not make sense. */
        fun change(work: (Diagram) -> Diagram?) {
            val before = current.value.diagram ?: return
            val after = work(before)
            if (after == null) {
                current.update { it.copy(message = R.string.diagram_no_sense) }
                return
            }
            history.changed(before)
            put(after)
        }

        fun undo() = current.value.diagram?.let { put(history.undo(it)) }

        fun redo() = current.value.diagram?.let { put(history.redo(it)) }

        private fun put(diagram: Diagram) {
            val stamped = diagram.copy(updatedAtEpochMs = System.currentTimeMillis())
            current.update {
                it.copy(
                    diagram = stamped,
                    picked = it.picked?.takeIf { id -> stamped.nodes.any { node -> node.id == id } },
                    message = null,
                    canUndo = history.canUndo,
                    canRedo = history.canRedo,
                )
            }
            // One at a time and in order, so that an older save can never land on a newer one.
            viewModelScope.launch { saving.withLock { withContext(dispatchers.io) { store.save(stamped) } } }
        }

        private val saving = Mutex()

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
