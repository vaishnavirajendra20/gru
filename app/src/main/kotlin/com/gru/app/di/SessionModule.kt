package com.gru.app.di

import android.content.Context
import com.gru.app.core.aiapi.LanguageModelProvider
import com.gru.app.core.aiapi.WritingModel
import com.gru.app.core.common.Clock
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.ConversationStore
import com.gru.app.core.memory.ContextBuilder
import com.gru.app.core.memory.SessionManager
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.modelmanager.CloudAccess
import com.gru.app.core.modelmanager.ModelLifecycle
import com.gru.app.core.modelmanager.ModelManager
import com.gru.app.core.reliability.PromptRunner
import com.gru.app.core.reliability.ReliabilityMetrics
import com.gru.app.core.reliability.StructuredGenerator
import com.gru.app.isOnline
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.withContext
import javax.inject.Singleton

/** Conversations: one database connection for the process. */
@Module
@InstallIn(SingletonComponent::class)
object SessionModule {
    @Provides
    @Singleton
    fun conversationStore(
        @ApplicationContext context: Context,
    ): ConversationStore = ConversationStore.open(context)

    /** One set of counters for the process, so the harness sees every feature. */
    @Provides
    @Singleton
    fun reliabilityMetrics(): ReliabilityMetrics = ReliabilityMetrics()

    /** Test questions are written by their own model when the student has added it (D-085). */
    @Provides
    fun writingModel(
        manager: ModelManager,
        lifecycle: ModelLifecycle,
        dispatchers: DispatcherProvider,
        cloud: CloudAccess,
        @ApplicationContext context: Context,
    ): WritingModel =
        object : WritingModel {
            override suspend fun <T> use(work: suspend () -> T): T {
                val asset = ModelCatalogue.models.first { it.asset.purpose == ModelPurpose.QUESTIONS }.asset
                // The cloud model writes the questions, so there is nothing to load.
                if (cloud.active() != null && isOnline(context)) return work()
                val file = withContext(dispatchers.io) { manager.installedFile(asset.id) } ?: return work()
                return lifecycle.borrowing(asset, file, LoadConfig(contextLength = asset.contextLength), work)
            }
        }

    @Provides
    fun structuredGenerator(
        runner: PromptRunner,
        metrics: ReliabilityMetrics,
    ): StructuredGenerator = StructuredGenerator(runner, metrics)

    @Provides
    fun sessionManager(
        store: ConversationStore,
        clock: Clock,
        ids: IdGenerator,
    ): SessionManager = SessionManager(store, clock, ids)

    @Provides
    fun contextBuilder(
        store: ConversationStore,
        provider: LanguageModelProvider,
        generator: StructuredGenerator,
        clock: Clock,
        ids: IdGenerator,
    ): ContextBuilder = ContextBuilder(store, provider, generator, clock, ids)
}
