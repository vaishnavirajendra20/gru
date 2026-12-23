package com.gru.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.gru.app.core.ingestion.DocumentImporter
import com.gru.app.core.storage.FileStore
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class GruApplication :
    Application(),
    Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var fileStore: FileStore

    /** Injected so that imports left unfinished are picked up, and a worker finds the pipeline connected. */
    @Inject lateinit var importer: DocumentImporter

    override fun onCreate() {
        super.onCreate()
        // Six mkdirs and a sweep of leftover temp files; cheap enough to finish before anything else writes.
        fileStore.ensureLayout()
        importer.refresh()
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()
}
