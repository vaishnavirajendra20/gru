package com.gru.app.feature.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import com.gru.app.core.device.DeviceMonitor
import com.gru.app.core.modelmanager.CloudAccess
import com.gru.app.core.modelmanager.ModelLifecycle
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
        lifecycle: ModelLifecycle,
        monitor: DeviceMonitor,
        cloudAccess: CloudAccess,
    ) : ViewModel() {
        val models = manager.models

        val cloud = cloudAccess.state

        /** Read when the screen opens. */
        val device = monitor.profile()

        /** What is in memory right now, which can differ from "loaded" while the model is paused. */
        val memory = lifecycle.status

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

        fun load(
            id: String,
            anyway: Boolean = false,
        ) {
            manager.load(id, anyway)
        }

        fun switchVersion(id: String) {
            manager.switchVersion(id)
        }

        fun removeOther(id: String) {
            manager.removeOther(id)
        }

        fun unload() {
            manager.unload()
        }

        fun remove(id: String) {
            manager.remove(id)
        }
    }
