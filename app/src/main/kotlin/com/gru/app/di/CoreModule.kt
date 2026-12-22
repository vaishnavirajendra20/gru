package com.gru.app.di

import android.content.Context
import android.util.Log
import com.gru.app.ai.litert.LiteRtLanguageModelProvider
import com.gru.app.core.aiapi.LanguageModelProvider
import com.gru.app.core.common.AndroidDispatchers
import com.gru.app.core.common.Clock
import com.gru.app.core.common.ContentFreeLogger
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.common.SystemClock
import com.gru.app.core.common.UuidGenerator
import com.gru.app.core.device.AndroidDeviceMonitor
import com.gru.app.core.device.DeviceMonitor
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.modelmanager.ModelManager
import com.gru.app.core.modelmanager.ModelServices
import com.gru.app.core.reliability.PromptRunner
import com.gru.app.core.storage.FileStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

/** The one place where interfaces meet implementations. Feature modules see only the interfaces. */
@Module
@InstallIn(SingletonComponent::class)
object CoreModule {
    @Provides
    fun dispatchers(): DispatcherProvider = AndroidDispatchers()

    @Provides
    fun clock(): Clock = SystemClock

    @Provides
    fun ids(): IdGenerator = UuidGenerator

    @Provides
    @Singleton
    fun logger(): ContentFreeLogger = ContentFreeLogger { Log.i("gru", it) }

    @Provides
    @Singleton
    fun fileStore(
        @ApplicationContext context: Context,
    ): FileStore = FileStore(context.filesDir)

    @Provides
    @Singleton
    fun languageModel(
        @ApplicationContext context: Context,
        dispatchers: DispatcherProvider,
    ): LanguageModelProvider = LiteRtLanguageModelProvider(context.cacheDir, dispatchers)

    @Provides
    @Singleton
    fun deviceMonitor(
        @ApplicationContext context: Context,
    ): DeviceMonitor = AndroidDeviceMonitor(context)

    @Provides
    fun promptRunner(provider: LanguageModelProvider): PromptRunner = PromptRunner(provider)

    /** Its scope lives as long as the process, so a model copy continues when the student leaves the screen. */
    @Provides
    @Singleton
    fun modelManager(
        store: FileStore,
        provider: LanguageModelProvider,
        device: DeviceMonitor,
        dispatchers: DispatcherProvider,
        logger: ContentFreeLogger,
    ): ModelManager {
        val services = ModelServices(dispatchers, SystemClock, logger)
        return ModelManager(ModelCatalogue.models, store, provider, device, CoroutineScope(SupervisorJob()), services)
    }
}
