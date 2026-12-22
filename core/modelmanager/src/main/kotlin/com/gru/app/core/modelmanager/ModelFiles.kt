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
import java.util.concurrent.CancellationException

private class TooLarge : RuntimeException()

private const val PART = ".part"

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
        store.delete(StorageArea.MODELS, path(model) + PART)
    }

    /**
     * Copies what [open] gives into place. The file appears only if size and checksum match the catalogue. An
     * interrupted copy carries on where it stopped; a cancelled one is thrown away. [onProgress] may throw a
     * cancellation, which stops the copy.
     */
    fun copy(
        model: CatalogueModel,
        open: () -> InputStream?,
        onProgress: (Long) -> Unit,
    ): AppError? {
        val resumed = store.resolve(StorageArea.MODELS, path(model) + PART).isFile
        val error = copyOnce(model, open, onProgress)
        // The old part may have come from another file, so a resumed copy that does not match starts over once.
        return if (resumed && error == AppError.ModelCorrupt) copyOnce(model, open, onProgress) else error
    }

    private fun copyOnce(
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
                resume = true,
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
            store.delete(StorageArea.MODELS, path(model) + PART)
            AppError.ModelCorrupt
        } catch (cancelled: CancellationException) {
            store.delete(StorageArea.MODELS, path(model) + PART)
            throw cancelled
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

    private fun path(model: CatalogueModel) = "${model.asset.id}/${model.asset.version}/${model.fileName}"

    /** A marker file: what is installed is read from disk, so there is no second record to disagree (D-027). */
    private fun acceptancePath(model: CatalogueModel) = "${model.asset.id}/licence-accepted"
}
