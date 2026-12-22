package com.gru.app.di

import android.content.Context
import com.gru.app.core.common.Clock
import com.gru.app.core.common.ContentFreeLogger
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.ingestion.DocumentImporter
import com.gru.app.core.ingestion.ImportServices
import com.gru.app.core.ingestion.PdfBoxTextExtractor
import com.gru.app.core.storage.FileStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object LibraryModule {
    @Provides
    @Singleton
    fun documentImporter(
        @ApplicationContext context: Context,
        files: FileStore,
        dispatchers: DispatcherProvider,
        clock: Clock,
        ids: IdGenerator,
        logger: ContentFreeLogger,
    ): DocumentImporter =
        DocumentImporter(
            DocumentStore.open(context),
            files,
            PdfBoxTextExtractor(context),
            CoroutineScope(SupervisorJob() + dispatchers.default),
            ImportServices(dispatchers, clock, ids, logger),
        )
}
