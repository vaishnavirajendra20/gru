package com.gru.app.di

import android.content.Context
import com.gru.app.ai.ink.PaddleHandwritingProvider
import com.gru.app.ai.math.TexTellerProvider
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.handwriting.HandwritingRecords
import com.gru.app.core.handwriting.Transcriber
import com.gru.app.core.modelmanager.ModelManager
import com.gru.app.core.storage.FileStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object HandwritingModule {
    /** Handwriting is read only when the student asks (plan T8.3.1); both readers load on first use. */
    @Provides
    @Singleton
    fun transcriber(
        @ApplicationContext context: Context,
        manager: ModelManager,
        ids: IdGenerator,
    ): Transcriber =
        Transcriber(
            PaddleHandwritingProvider(context, modelFile = { manager.installedFile("ppocrv6-medium-rec") }),
            TexTellerProvider(
                context,
                encoderFile = { manager.installedFile("texteller3-encoder") },
                decoderFile = { manager.installedFile("texteller3-decoder") },
            ),
            ids::newId,
            System::currentTimeMillis,
        )

    @Provides
    fun handwritingRecords(store: FileStore) = HandwritingRecords(store)
}
