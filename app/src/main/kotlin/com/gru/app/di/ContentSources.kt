package com.gru.app.di

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.gru.app.core.ingestion.ImportSources
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import java.io.File
import java.io.InputStream

/** Files chosen with the system picker, and pages scanned into the app's own folder. */
class ContentSources(
    private val context: Context,
    private val files: FileStore,
) : ImportSources {
    override fun open(source: String): InputStream? = context.contentResolver.openInputStream(source.toUri())

    override fun release(source: String) {
        val uri = source.toUri()
        if (uri.scheme == "file") {
            val file = File(uri.path ?: return)
            val incoming = files.resolve(StorageArea.DOCUMENTS, "incoming")
            if (file.parentFile?.canonicalFile == incoming) file.delete()
        } else {
            // Nothing to give back when the grant was not a lasting one.
            runCatching { context.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
    }
}
