package com.gru.app.di

import android.content.Context
import android.os.Build
import com.gru.app.CloudKeyStore
import com.gru.app.ai.cloud.HttpCloudClient
import com.gru.app.ai.litert.LiteRtLanguageModelProvider
import com.gru.app.core.aiapi.CloudClient
import com.gru.app.core.aiapi.LanguageModelProvider
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.device.DeviceMonitor
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.modelmanager.AcceleratedLoader
import com.gru.app.core.modelmanager.CloudAccess
import com.gru.app.core.modelmanager.FileLoadMarker
import com.gru.app.core.modelmanager.HybridLanguageModelProvider
import com.gru.app.core.modelmanager.ModelLifecycle
import com.gru.app.core.modelmanager.ModelManager
import com.gru.app.core.storage.FileStore
import com.gru.app.isOnline
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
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
        lifecycle: ModelLifecycle,
        store: FileStore,
        // The local model only: a cloud model must not be what gets timed.
    ): AcceleratedLoader = AcceleratedLoader(lifecycle, store, "${Build.FINGERPRINT} ${LiteRtLanguageModelProvider.RUNTIME}")

    @Provides
    @Singleton
    fun cloudClient(dispatchers: DispatcherProvider): CloudClient = HttpCloudClient(dispatchers)

    @Provides
    @Singleton
    fun cloudAccess(
        @ApplicationContext context: Context,
        client: CloudClient,
    ): CloudAccess = CloudAccess(CloudKeyStore(context), client)

    /** What every feature asks: the local model, or the cloud one the user switched on. */
    @Provides
    @Singleton
    fun languageModel(
        @ApplicationContext context: Context,
        lifecycle: ModelLifecycle,
        client: CloudClient,
        access: CloudAccess,
        manager: Lazy<ModelManager>,
        dispatchers: DispatcherProvider,
    ): LanguageModelProvider =
        HybridLanguageModelProvider(lifecycle, client, access, { isOnline(context) }) {
            val models = manager.get()
            val installed =
                withContext(dispatchers.io) {
                    ModelCatalogue.models
                        .map { it.asset }
                        .firstOrNull { it.purpose == ModelPurpose.LANGUAGE && models.installedFile(it.id) != null }
                }
            installed?.let { models.load(it.id).join() }
        }
}
