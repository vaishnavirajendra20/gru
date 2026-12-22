package com.gru.app.di

import android.content.Context
import com.gru.app.core.aiapi.LanguageModelProvider
import com.gru.app.core.common.Clock
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.ConversationStore
import com.gru.app.core.memory.ContextBuilder
import com.gru.app.core.memory.SessionManager
import com.gru.app.core.reliability.PromptRunner
import com.gru.app.core.reliability.ReliabilityMetrics
import com.gru.app.core.reliability.StructuredGenerator
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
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
