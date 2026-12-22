package com.gru.app.core.modelmanager

import com.gru.app.core.model.CatalogueModel
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea

/** Which versions of a model are on the device, and which one is in use. Read from disk every time. */
internal class InstalledVersions(
    private val store: FileStore,
    private val files: ModelFiles,
) {
    /** Null makes the newest installed version the one in use. */
    fun prefer(
        model: CatalogueModel,
        version: String?,
    ) {
        val path = "${model.asset.id}/active-version"
        if (version == null) {
            store.delete(StorageArea.MODELS, path)
        } else {
            store.write(StorageArea.MODELS, path, version.byteInputStream())
        }
    }

    /** [status] brought up to date with what is on disk. */
    fun describe(status: ModelStatus): ModelStatus {
        val installed = status.model.releases.filter { files.file(it).isFile }
        val choice = store.resolve(StorageArea.MODELS, "${status.model.asset.id}/active-version")
        val preferred = choice.takeIf { it.isFile }?.readText()
        val active = installed.firstOrNull { it.asset.version == preferred } ?: installed.firstOrNull() ?: status.model
        val onDisk = if (installed.isEmpty()) ModelState.NotInstalled else ModelState.Installed
        return status.copy(
            state = if (status.state == ModelState.Loaded) status.state else onDisk,
            licenceAccepted = files.isAccepted(status.model),
            active = active,
            other = installed.firstOrNull { it != active },
            updateAvailable = installed.isNotEmpty() && status.model !in installed,
        )
    }
}
