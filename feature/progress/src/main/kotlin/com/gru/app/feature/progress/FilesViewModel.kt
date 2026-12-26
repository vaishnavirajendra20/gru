package com.gru.app.feature.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.learning.CrossDocument
import com.gru.app.core.learning.Learning
import com.gru.app.core.learning.OtherName
import com.gru.app.core.learning.SharedDefinition
import com.gru.app.core.learning.titles
import com.gru.app.core.model.ConceptSource
import com.gru.app.core.model.StudyConcept
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FilesState(
    val loading: Boolean = true,
    val concepts: List<StudyConcept> = emptyList(),
    val sources: List<ConceptSource> = emptyList(),
    val titles: Map<String, String> = emptyMap(),
    val definitions: List<SharedDefinition> = emptyList(),
    val otherNames: List<OtherName> = emptyList(),
    /** The files picked for comparing, at most two. */
    val picked: List<String> = emptyList(),
) {
    val comparison
        get() = picked.takeIf { it.size == 2 }?.let { CrossDocument.compare(concepts, sources, it[0], it[1]) }
}

@HiltViewModel
class FilesViewModel
    @Inject
    constructor(
        private val learning: Learning,
    ) : ViewModel() {
        private val mutable = MutableStateFlow(FilesState())
        val state: StateFlow<FilesState> = mutable.asStateFlow()

        init {
            change { learning.refresh() }
        }

        fun prefer(
            conceptId: String,
            documentId: String,
        ) = change { learning.prefer(conceptId, documentId) }

        fun pick(documentId: String) =
            mutable.update {
                val picked = if (documentId in it.picked) it.picked - documentId else (it.picked + documentId).takeLast(2)
                it.copy(picked = picked)
            }

        private fun change(action: suspend () -> Unit) {
            viewModelScope.launch(Dispatchers.Default) {
                action()
                val concepts = learning.store.concepts()
                val sources = learning.store.sources()
                val titles = learning.titles()
                mutable.update {
                    FilesState(
                        false,
                        concepts,
                        sources,
                        titles.filterKeys { id -> sources.any { source -> source.documentId == id } },
                        CrossDocument.definitions(concepts, sources),
                        CrossDocument.otherNames(concepts, sources),
                        it.picked,
                    )
                }
            }
        }
    }
