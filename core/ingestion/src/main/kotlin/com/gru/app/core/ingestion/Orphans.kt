package com.gru.app.core.ingestion

import com.gru.app.core.database.DocumentStore
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import com.gru.app.core.storage.names

/**
 * Removes the folders of documents that no longer exist, which a process killed while deleting leaves behind. The
 * folders are listed first: a new import has its database row before it has any file.
 */
suspend fun sweepOrphans(
    files: FileStore,
    store: DocumentStore,
) {
    val folders = files.names(StorageArea.DOCUMENTS)
    val known = store.documents().map { it.id }.toSet()
    // Scanned pages still waiting to be imported are not a document's folder; [Scans] ages them out itself.
    folders.filterNot { it in known || it == INCOMING }.forEach { files.delete(StorageArea.DOCUMENTS, it) }
}
