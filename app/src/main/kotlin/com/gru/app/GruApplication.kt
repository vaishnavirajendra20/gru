package com.gru.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.gru.app.core.storage.FileStore
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class GruApplication :
    Application(),
    Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var fileStore: FileStore

    override fun onCreate() {
        super.onCreate()
        // Six mkdirs and a sweep of leftover temp files; cheap enough to finish before anything else writes.
        fileStore.ensureLayout()
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()
}
