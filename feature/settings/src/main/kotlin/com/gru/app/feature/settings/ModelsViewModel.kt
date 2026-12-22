package com.gru.app.feature.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import com.gru.app.core.modelmanager.ModelManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

@HiltViewModel
class ModelsViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val manager: ModelManager,
    ) : ViewModel() {
        val models = manager.models

        init {
            manager.refresh()
        }

        fun acceptLicence(id: String) {
            manager.acceptLicence(id)
        }

        /** [uri] comes from the system file picker, so it covers internal storage, USB drives and SD cards. */
        fun import(
            id: String,
            uri: Uri,
        ) {
            val resolver = context.contentResolver
            manager.import(id) { resolver.openInputStream(uri) }
        }

        fun cancelImport() = manager.cancelImport()

        fun load(id: String) {
            manager.load(id)
        }

        fun unload() {
            manager.unload()
        }

        fun remove(id: String) {
            manager.remove(id)
        }
    }
