package com.gru.app.feature.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.backup.MemorySnapshot
import com.gru.app.core.database.ConversationStore
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.MemoryStore
import com.gru.app.core.ingestion.DocumentImporter
import com.gru.app.core.model.Document
import com.gru.app.core.model.MemoryRecord
import com.gru.app.core.model.Provenance
import com.gru.app.core.model.SessionChats
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** What is remembered, for the student to read, correct and delete (plan T5.9.5). */
@HiltViewModel
class MemoryViewModel
    @Inject
    constructor(
        private val store: MemoryStore,
        private val documents: DocumentStore,
        private val conversations: ConversationStore,
        private val importer: DocumentImporter,
        @ApplicationContext private val context: Context,
        private val open: SessionChats,
    ) : ViewModel() {
        private val listed = MutableStateFlow(emptyList<Document>())
        val files: StateFlow<List<Document>> = listed.asStateFlow()

        private val exported = MutableStateFlow(false)
        val saved: StateFlow<Boolean> = exported.asStateFlow()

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

        /** Null clears the chats that are about no particular file. */
        fun clearChats(documentId: String?) =
            change {
                documentId?.let(open::forget)
                conversations.conversations().filter { it.documentId == documentId }.forEach { conversations.delete(it.id) }
            }

        fun removeFile(documentId: String) = change { importer.remove(documentId).join() }

        fun export(to: Uri) =
            change {
                val text = MemorySnapshot.write(store.current(), System.currentTimeMillis())
                withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openOutputStream(to, "wt")?.use { it.write(text.toByteArray()) } }
                }.onSuccess { exported.value = it != null }
            }

        private fun change(action: suspend () -> Unit) {
            viewModelScope.launch {
                action()
                mutable.value = store.current()
                listed.value = documents.documents()
            }
        }
    }
