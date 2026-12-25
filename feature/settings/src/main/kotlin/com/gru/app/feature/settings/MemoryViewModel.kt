package com.gru.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.database.MemoryStore
import com.gru.app.core.model.MemoryRecord
import com.gru.app.core.model.Provenance
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What is remembered, for the student to read, correct and delete (plan T5.9.5). */
@HiltViewModel
class MemoryViewModel
    @Inject
    constructor(
        private val store: MemoryStore,
    ) : ViewModel() {
        private val mutable = MutableStateFlow(emptyList<MemoryRecord>())
        val records: StateFlow<List<MemoryRecord>> = mutable.asStateFlow()

        init {
            change {}
        }

        /** The student's own correction counts as their word. */
        fun edit(
            record: MemoryRecord,
            value: String,
        ) {
            if (value.isBlank() || value == record.about.value) return
            val about =
                record.about.copy(value = value.trim(), provenance = Provenance.EXPLICIT, confidence = 1f, source = "You changed it")
            change { store.update(record.copy(about = about, confirmedAt = System.currentTimeMillis())) }
        }

        fun delete(record: MemoryRecord) = change { store.forget(record) }

        fun deleteAll() = change { store.forgetAll() }

        private fun change(action: suspend () -> Unit) {
            viewModelScope.launch {
                action()
                mutable.value = store.current()
            }
        }
    }
