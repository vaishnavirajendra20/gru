package com.gru.app.feature.diagram

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.diagram.DiagramStore
import com.gru.app.core.model.Diagram
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class Diagrams(
    val saved: List<Diagram> = emptyList(),
    val files: List<Document> = emptyList(),
    val making: Boolean = false,
    val nothing: Boolean = false,
)

/** A diagram just made, to be opened. */
data class Made(
    val id: String,
    val leftOut: Int,
)

@HiltViewModel
class DiagramsViewModel
    @Inject
    constructor(
        private val store: DiagramStore,
        private val documents: DocumentStore,
        private val maker: DiagramMaker,
        private val dispatchers: DispatcherProvider,
    ) : ViewModel() {
        private val current = MutableStateFlow(Diagrams())
        val state: StateFlow<Diagrams> = current.asStateFlow()
        private val opened = Channel<Made>(Channel.BUFFERED)
        val made = opened.receiveAsFlow()

        fun refresh() {
            viewModelScope.launch {
                val saved = withContext(dispatchers.io) { store.list() }
                val files = documents.documents().filter { it.state == DocumentState.READY }
                current.update { it.copy(saved = saved, files = files) }
            }
        }

        private var making: Job? = null

        fun stop() {
            making?.cancel()
            current.update { it.copy(making = false) }
        }

        fun make(wanted: Wanted) {
            if (current.value.making) return
            current.update { it.copy(making = true, nothing = false) }
            making =
                viewModelScope.launch {
                    val built = withContext(dispatchers.default) { maker.make(wanted) }
                    current.update { it.copy(making = false, nothing = built == null) }
                    if (built != null) opened.send(Made(built.diagram.id, built.leftOut))
                }
        }

        fun delete(id: String) {
            viewModelScope.launch {
                withContext(dispatchers.io) { store.delete(id) }
                refresh()
            }
        }
    }
