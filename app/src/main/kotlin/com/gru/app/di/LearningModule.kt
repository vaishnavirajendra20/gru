package com.gru.app.di

import android.content.Context
import com.gru.app.RevisionReminders
import com.gru.app.core.database.AttemptStore
import com.gru.app.core.database.ChunkContext
import com.gru.app.core.database.ConversationStore
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.LearningStore
import com.gru.app.core.database.LibraryFeed
import com.gru.app.core.database.TestStore
import com.gru.app.core.learning.Learning
import com.gru.app.core.learning.Records
import com.gru.app.core.learning.Reminders
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** The learning record of Stage 10. */
@Module
@InstallIn(SingletonComponent::class)
object LearningModule {
    @Provides
    fun reminders(
        @ApplicationContext context: Context,
    ): Reminders = RevisionReminders(context)

    @Provides
    @Singleton
    fun learning(
        @ApplicationContext context: Context,
        documents: DocumentStore,
        conversations: ConversationStore,
    ): Learning =
        Learning(
            Records(
                documents,
                ChunkContext.open(context),
                LibraryFeed.open(context),
                conversations,
                AttemptStore.open(context),
                TestStore.open(context),
            ),
            LearningStore.open(context),
        )
}
