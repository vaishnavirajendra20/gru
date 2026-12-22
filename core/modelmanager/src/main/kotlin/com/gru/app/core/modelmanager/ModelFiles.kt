package com.gru.app.core.modelmanager

import com.gru.app.core.common.AppResult
import com.gru.app.core.model.AppError
import com.gru.app.core.model.CatalogueModel
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import com.gru.app.core.storage.WriteCheck
import java.io.File
import java.io.IOException
import java.io.InputStream

private class TooLarge : RuntimeException()

/** What is on disk for each model: the file itself and the record of the accepted licence. */
internal class ModelFiles(
    private val store: FileStore,
) {
    fun file(model: CatalogueModel): File = store.resolve(StorageArea.MODELS, path(model))

    fun isAccepted(model: CatalogueModel): Boolean {
        val record = store.resolve(StorageArea.MODELS, acceptancePath(model))
        return record.isFile && record.readText().lineSequence().first() == model.asset.licenceId
    }

    fun accept(
        model: CatalogueModel,
        atMillis: Long,
    ): AppError? {
        val record = "${model.asset.licenceId}\n$atMillis"
        val written = store.write(StorageArea.MODELS, acceptancePath(model), record.byteInputStream())
        return (written as? AppResult.Err)?.error
    }

    fun delete(model: CatalogueModel) {
        store.delete(StorageArea.MODELS, path(model))
    }

    /**
     * Copies what [open] gives into place. The file appears only if size and checksum match the catalogue.
     * [onProgress] may throw a cancellation, which stops the copy.
     */
    fun copy(
        model: CatalogueModel,
        open: () -> InputStream?,
        onProgress: (Long) -> Unit,
    ): AppError? {
        val asset = model.asset
        val check =
            WriteCheck(
                onProgress = {
                    if (it > asset.sizeBytes) throw TooLarge()
                    onProgress(it)
                },
                reject = { bytes, sha256 ->
                    AppError.ModelCorrupt.takeIf { bytes != asset.sizeBytes || sha256 != asset.sha256 }
                },
            )
        return try {
            when (val source = open()) {
                null -> {
                    AppError.FileUnreadable
                }

                else -> {
                    source.use {
                        val result = store.write(StorageArea.MODELS, path(model), it, asset.sizeBytes, check)
                        (result as? AppResult.Err)?.error
                    }
                }
            }
        } catch (ignored: TooLarge) {
            AppError.ModelCorrupt
        } catch (ignored: IOException) {
            AppError.FileUnreadable
        } catch (ignored: SecurityException) {
            AppError.FileUnreadable
        }
    }

    /** The checks that cost nothing: licence, presence, size and free storage. */
    fun quickError(model: CatalogueModel): AppError? {
        val file = file(model)
        return when {
            !isAccepted(model) -> AppError.LicenceNotAccepted
            !file.isFile -> AppError.ModelMissing
            file.length() != model.asset.sizeBytes -> AppError.ModelCorrupt
            !store.hasRoomFor(0) -> AppError.StorageFull
            else -> null
        }
    }

    fun checksumError(
        model: CatalogueModel,
        onProgress: (Long) -> Unit,
    ): AppError? =
        try {
            AppError.ModelCorrupt.takeIf { store.sha256(file(model), onProgress) != model.asset.sha256 }
        } catch (ignored: IOException) {
            AppError.FileUnreadable
        }

    private fun path(model: CatalogueModel) = "${model.asset.id}/${model.fileName}"

    /** A marker file until Part 2.9 adds the model table to the database. */
    private fun acceptancePath(model: CatalogueModel) = "${model.asset.id}/licence-accepted"
}
