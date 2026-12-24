package com.gru.app.feature.notebook

import com.gru.app.core.common.AppResult
import com.gru.app.core.model.InkFile
import com.gru.app.core.model.InkSheet
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The stroke files of drawings. Every finished stroke is written at once, whole and atomically, so a killed app loses
 * no more than the line being drawn. It outlives the screens.
 */
@Singleton
class InkStore
    @Inject
    constructor(
        private val files: FileStore,
    ) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        // One queue with one reader: writes happen in the order they were asked for.
        private val queue = Channel<suspend () -> Unit>(Channel.UNLIMITED)
        private val latest = ConcurrentHashMap<String, InkSheet>()

        // What still has to point at a file, kept until it has been done. Only the queue's reader touches it.
        private val pointing = mutableMapOf<String, suspend () -> Unit>()
        private val unwritten = MutableStateFlow(false)

        init {
            // A job that fails, as on a full disk, must not stop the ones behind it.
            scope.launch {
                for (job in queue) runCatching { job() }.onFailure { unwritten.value = true }
            }
        }

        /** True while the newest strokes could not be written, as when storage is full. */
        val failed: StateFlow<Boolean> = unwritten

        /** [then] runs once the file is there, to point at it. */
        fun save(
            name: String,
            sheet: InkSheet,
            then: (suspend () -> Unit)? = null,
        ) {
            latest[name] = sheet
            queue.trySend {
                // A newer sheet is already waiting; only that one needs writing.
                if (then != null || latest[name] === sheet) {
                    then?.let { pointing[name] = it }
                    val written = write(name, latest.getValue(name))
                    unwritten.value = !written
                    if (written) {
                        pointing[name]?.invoke()
                        pointing.remove(name)
                    }
                }
            }
        }

        /** The drawing as last saved; null if its file cannot be read. */
        suspend fun load(name: String): InkSheet? =
            latest[name] ?: withContext(Dispatchers.IO) {
                try {
                    files.resolve(StorageArea.NOTEBOOKS, name).inputStream().use(InkFile::read)
                } catch (ignored: IOException) {
                    null
                }
            }

        /** Returns when everything saved so far is on disk. */
        suspend fun flush() {
            val done = CompletableDeferred<Unit>()
            queue.trySend { done.complete(Unit) }
            done.await()
        }

        private fun write(
            name: String,
            sheet: InkSheet,
        ): Boolean {
            val bytes = ByteArrayOutputStream().also { InkFile.write(sheet, it) }.toByteArray()
            return files.write(StorageArea.NOTEBOOKS, name, bytes.inputStream(), bytes.size.toLong()) is AppResult.Ok
        }
    }
