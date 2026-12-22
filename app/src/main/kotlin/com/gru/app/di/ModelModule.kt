package com.gru.app.di

import android.content.Context
import android.os.Build
import com.gru.app.ai.litert.LiteRtLanguageModelProvider
import com.gru.app.core.aiapi.LanguageModelProvider
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.device.DeviceMonitor
import com.gru.app.core.modelmanager.AcceleratedLoader
import com.gru.app.core.modelmanager.FileLoadMarker
import com.gru.app.core.modelmanager.ModelLifecycle
import com.gru.app.core.storage.FileStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

/** The runtime is reachable only through its lifecycle owner, so nothing else can load or keep a model. */
@Module
@InstallIn(SingletonComponent::class)
object ModelModule {
    @Provides
    @Singleton
    fun modelLifecycle(
        @ApplicationContext context: Context,
        dispatchers: DispatcherProvider,
        device: DeviceMonitor,
        store: FileStore,
    ): ModelLifecycle {
        val runtime = LiteRtLanguageModelProvider(context.cacheDir, dispatchers)
        val scope = CoroutineScope(SupervisorJob() + dispatchers.default)
        return ModelLifecycle(runtime, device, scope, FileLoadMarker(store)).also { it.watch() }
    }

    /** What was learnt about accelerators holds until the system or the runtime changes. */
    @Provides
    fun acceleratedLoader(
        provider: LanguageModelProvider,
        store: FileStore,
    ): AcceleratedLoader = AcceleratedLoader(provider, store, "${Build.FINGERPRINT} ${LiteRtLanguageModelProvider.RUNTIME}")

    @Provides
    fun languageModel(lifecycle: ModelLifecycle): LanguageModelProvider = lifecycle
}
