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
import com.gru.app.core.retrieval.KeywordRetriever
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
    fun documentStore(
        @ApplicationContext context: Context,
    ): DocumentStore = DocumentStore.open(context)

    @Provides
    fun keywordRetriever(store: DocumentStore): KeywordRetriever = KeywordRetriever(store)

    @Provides
    @Singleton
    fun documentImporter(
        @ApplicationContext context: Context,
        store: DocumentStore,
        files: FileStore,
        dispatchers: DispatcherProvider,
        clock: Clock,
        ids: IdGenerator,
        logger: ContentFreeLogger,
    ): DocumentImporter =
        DocumentImporter(
            store,
            files,
            PdfBoxTextExtractor(context),
            CoroutineScope(SupervisorJob() + dispatchers.default),
            ImportServices(dispatchers, clock, ids, logger),
        )
}
