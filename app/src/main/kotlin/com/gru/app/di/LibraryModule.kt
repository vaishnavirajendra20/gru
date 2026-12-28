package com.gru.app.di

import android.content.Context
import com.gru.app.ai.embedding.OnnxEmbeddingProvider
import com.gru.app.ai.math.Pix2TextProvider
import com.gru.app.ai.ocr.PaddleOcrProvider
import com.gru.app.core.aiapi.EmbeddingProvider
import com.gru.app.core.aiapi.LanguageModelProvider
import com.gru.app.core.aiapi.MathRecognitionProvider
import com.gru.app.core.aiapi.OcrProvider
import com.gru.app.core.common.AppResult
import com.gru.app.core.common.Clock
import com.gru.app.core.common.ContentFreeLogger
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.AnnotationStore
import com.gru.app.core.database.ChunkContext
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.ImportStore
import com.gru.app.core.database.IndexStore
import com.gru.app.core.database.LibraryFeed
import com.gru.app.core.database.LibraryStore
import com.gru.app.core.database.NoteBlockStore
import com.gru.app.core.database.NotebookStore
import com.gru.app.core.database.TestStore
import com.gru.app.core.database.VectorStore
import com.gru.app.core.device.DeviceMonitor
import com.gru.app.core.device.postponeBackgroundWork
import com.gru.app.core.ingestion.AndroidDerivedPdf
import com.gru.app.core.ingestion.AndroidPageImages
import com.gru.app.core.ingestion.Chunker
import com.gru.app.core.ingestion.DocumentImporter
import com.gru.app.core.ingestion.DocxParser
import com.gru.app.core.ingestion.ImageParser
import com.gru.app.core.ingestion.ImportPipeline
import com.gru.app.core.ingestion.ImportServices
import com.gru.app.core.ingestion.ImportSources
import com.gru.app.core.ingestion.LibraryExport
import com.gru.app.core.ingestion.NotesExport
import com.gru.app.core.ingestion.PageReader
import com.gru.app.core.ingestion.PdfBoxOutliner
import com.gru.app.core.ingestion.PdfBoxTextExtractor
import com.gru.app.core.ingestion.PdfParser
import com.gru.app.core.ingestion.Reanchoring
import com.gru.app.core.ingestion.Scans
import com.gru.app.core.ingestion.SlidesParser
import com.gru.app.core.ingestion.Structures
import com.gru.app.core.ingestion.TextParser
import com.gru.app.core.ingestion.WorkImportScheduler
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.modelmanager.ModelLifecycle
import com.gru.app.core.modelmanager.ModelManager
import com.gru.app.core.modelmanager.ScheduledEmbeddingProvider
import com.gru.app.core.reliability.ReliabilityMetrics
import com.gru.app.core.reliability.StructuredGenerator
import com.gru.app.core.retrieval.ContextAssembler
import com.gru.app.core.retrieval.EmbeddingIndexer
import com.gru.app.core.retrieval.FlatVectorIndex
import com.gru.app.core.retrieval.GroundedAnswerer
import com.gru.app.core.retrieval.HybridRetriever
import com.gru.app.core.retrieval.IndexKeeper
import com.gru.app.core.retrieval.KeywordRetriever
import com.gru.app.core.retrieval.RoutedRetriever
import com.gru.app.core.retrieval.vectorKey
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.NoteJournal
import com.gru.app.core.storage.StorageArea
import com.gru.app.feature.notebook.Autosave
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object LibraryModule {
    @Provides
    @Singleton
    fun testStore(
        @ApplicationContext context: Context,
    ): TestStore = TestStore.open(context)

    @Provides
    @Singleton
    fun documentStore(
        @ApplicationContext context: Context,
    ): DocumentStore = DocumentStore.open(context)

    @Provides
    @Singleton
    fun libraryFeed(
        @ApplicationContext context: Context,
    ): LibraryFeed = LibraryFeed.open(context)

    @Provides
    @Singleton
    fun libraryStore(
        @ApplicationContext context: Context,
    ): LibraryStore = LibraryStore.open(context)

    @Provides
    fun libraryExport(
        files: FileStore,
        store: DocumentStore,
        library: LibraryStore,
        feed: LibraryFeed,
        annotations: AnnotationStore,
        notebooks: NotebookStore,
        blocks: NoteBlockStore,
    ): LibraryExport = LibraryExport(files, store, library, feed, annotations, NotesExport(files, notebooks, blocks, store))

    @Provides
    @Singleton
    fun annotationStore(
        @ApplicationContext context: Context,
    ): AnnotationStore = AnnotationStore.open(context)

    @Provides
    @Singleton
    fun notebookStore(
        @ApplicationContext context: Context,
    ): NotebookStore = NotebookStore.open(context)

    @Provides
    @Singleton
    fun noteBlockStore(
        @ApplicationContext context: Context,
    ): NoteBlockStore = NoteBlockStore.open(context)

    @Provides
    @Singleton
    fun autosave(
        files: FileStore,
        blocks: NoteBlockStore,
        dispatchers: DispatcherProvider,
    ): Autosave =
        Autosave(
            NoteJournal(files.resolve(StorageArea.NOTEBOOKS, "journal")),
            CoroutineScope(SupervisorJob() + dispatchers.io),
            blocks::setText,
            blocks::setTitle,
        )

    @Provides
    @Singleton
    fun importStore(
        @ApplicationContext context: Context,
    ): ImportStore = ImportStore.open(context)

    @Provides
    @Singleton
    fun vectorStore(
        @ApplicationContext context: Context,
    ): VectorStore = VectorStore.open(context)

    @Provides
    @Singleton
    fun embeddingProvider(
        @ApplicationContext context: Context,
        manager: ModelManager,
        lifecycle: ModelLifecycle,
        device: DeviceMonitor,
        dispatchers: DispatcherProvider,
    ): EmbeddingProvider {
        val asset = ModelCatalogue.models.first { it.asset.purpose == ModelPurpose.SEARCH }.asset
        val model =
            OnnxEmbeddingProvider(
                context,
                asset,
                // Versions are kept in folders named after them (D-027).
                installedVersion = { manager.installedFile(asset.id)?.parentFile?.name ?: asset.version },
            ) { manager.installedFile(asset.id) }
        CoroutineScope(dispatchers.default).launch { device.memoryPressure.collect { model.release() } }
        return ScheduledEmbeddingProvider(model, lifecycle)
    }

    @Provides
    @Singleton
    fun embeddingIndexer(
        @ApplicationContext context: Context,
        device: DeviceMonitor,
        store: VectorStore,
        provider: EmbeddingProvider,
        dispatchers: DispatcherProvider,
    ): EmbeddingIndexer =
        EmbeddingIndexer(
            store,
            provider,
            CoroutineScope(SupervisorJob() + dispatchers.default),
            mayIndex = {
                !postponeBackgroundWork(
                    device.thermalStatus.first(),
                    device.batteryPercent(),
                    device.charging(),
                    device.powerSave.first(),
                )
            },
            onPaused = { IndexWorker.enqueue(context) },
        )

    @Provides
    @Singleton
    fun indexKeeper(
        @ApplicationContext context: Context,
        indexer: EmbeddingIndexer,
    ): IndexKeeper = IndexKeeper(IndexStore.open(context), indexer)

    @Provides
    fun routedRetriever(
        hybrid: HybridRetriever,
        documents: DocumentStore,
        context: ChunkContext,
    ): RoutedRetriever = RoutedRetriever(hybrid, KeywordRetriever(documents), context, documents)

    @Provides
    fun hybridRetriever(
        documents: DocumentStore,
        vectors: VectorStore,
        provider: EmbeddingProvider,
    ): HybridRetriever = HybridRetriever(KeywordRetriever(documents), provider, FlatVectorIndex(vectors, { provider.vectorKey }), vectors)

    @Provides
    fun groundedAnswerer(
        router: RoutedRetriever,
        generator: StructuredGenerator,
        model: LanguageModelProvider,
        metrics: ReliabilityMetrics,
        chunks: ChunkContext,
    ): GroundedAnswerer =
        GroundedAnswerer(
            router::retrieve,
            generator,
            { model.capabilities()?.modelId },
            metrics,
            ContextAssembler({ id, at -> chunks.neighbours(id, at) }, {
                model.capabilities()?.contextLength
            }) { text -> (model.countTokens(text) as? AppResult.Ok)?.value ?: text.length },
            retrieveAbout = router::concept,
        )

    @Provides
    fun importServices(
        dispatchers: DispatcherProvider,
        clock: Clock,
        ids: IdGenerator,
        logger: ContentFreeLogger,
    ): ImportServices = ImportServices(dispatchers, clock, ids, logger)

    @Provides
    @Singleton
    fun scans(files: FileStore): Scans = Scans(files)

    @Provides
    @Singleton
    fun ocrProvider(
        @ApplicationContext context: Context,
        manager: ModelManager,
    ): OcrProvider =
        PaddleOcrProvider(
            context,
            detectorFile = { manager.installedFile("ppocrv5-mobile-det") },
            readerFile = { manager.installedFile("ppocrv5-en-mobile-rec") },
        )

    @Provides
    @Singleton
    fun formulaProvider(
        @ApplicationContext context: Context,
        manager: ModelManager,
    ): MathRecognitionProvider =
        Pix2TextProvider(
            context,
            encoderFile = { manager.installedFile("pix2text-mfr-encoder") },
            decoderFile = { manager.installedFile("pix2text-mfr-decoder") },
        )

    @Provides
    @Singleton
    fun chunkContext(
        @ApplicationContext context: Context,
    ): ChunkContext = ChunkContext.open(context)

    @Provides
    @Singleton
    fun structures(
        @ApplicationContext context: Context,
        store: DocumentStore,
        files: FileStore,
    ): Structures = Structures(store, files, PdfBoxOutliner(context))

    @Provides
    @Singleton
    fun importPipeline(
        @ApplicationContext context: Context,
        store: DocumentStore,
        jobs: ImportStore,
        files: FileStore,
        services: ImportServices,
        ocr: OcrProvider,
        formulas: MathRecognitionProvider,
        structures: Structures,
        embeddings: EmbeddingProvider,
        annotations: AnnotationStore,
    ): ImportPipeline =
        ImportPipeline(
            store,
            jobs,
            files,
            ContentSources(context, files),
            listOf(PdfParser(PdfBoxTextExtractor(context)), ImageParser(), TextParser(), DocxParser(), SlidesParser()),
            AndroidDerivedPdf(),
            PageReader(AndroidPageImages(files), ocr, formulas),
            structures,
            Chunker(count = embeddings::countTokens),
            services,
            Reanchoring(store, annotations, files)::run,
        )

    @Provides
    @Singleton
    fun documentImporter(
        @ApplicationContext context: Context,
        store: DocumentStore,
        jobs: ImportStore,
        pipeline: ImportPipeline,
        indexer: EmbeddingIndexer,
        keeper: IndexKeeper,
        services: ImportServices,
    ): DocumentImporter {
        val importer =
            DocumentImporter(
                store,
                jobs,
                pipeline,
                WorkImportScheduler(context),
                CoroutineScope(SupervisorJob() + services.dispatchers.default),
                services,
            )
        pipeline.hooks = importer.hooks({ indexer.update().join() }, keeper::wordsValid)
        return importer
    }
}
