package com.gru.app.di

import android.content.Context
import com.gru.app.core.aiapi.LanguageModelProvider
import com.gru.app.core.common.Clock
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.ConversationStore
import com.gru.app.core.memory.ContextBuilder
import com.gru.app.core.memory.SessionManager
import com.gru.app.core.reliability.PromptRunner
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
        runner: PromptRunner,
        clock: Clock,
        ids: IdGenerator,
    ): ContextBuilder = ContextBuilder(store, provider, runner, clock, ids)
}
