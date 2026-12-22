package com.gru.app.core.modelmanager

import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea

/** Remembers, across processes, that a model was in memory, so a crash or a kill can be told from a clean unload. */
interface LoadMarker {
    fun set(modelId: String)

    fun clear()

    fun read(): String?
}

class FileLoadMarker(
    private val store: FileStore,
) : LoadMarker {
    override fun set(modelId: String) {
        // Losing the marker only loses the "load it again" notice, so a failed write is not an error.
        store.write(StorageArea.MODELS, NAME, modelId.byteInputStream())
    }

    override fun clear() {
        store.delete(StorageArea.MODELS, NAME)
    }

    override fun read(): String? = store.resolve(StorageArea.MODELS, NAME).takeIf { it.isFile }?.readText()

    private companion object {
        const val NAME = "loaded-model"
    }
}
