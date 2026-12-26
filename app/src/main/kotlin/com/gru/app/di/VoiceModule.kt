package com.gru.app.di

import android.content.Context
import com.gru.app.ai.speech.WhisperRecognitionProvider
import com.gru.app.core.aiapi.SpeechRecognitionProvider
import com.gru.app.core.modelmanager.ModelManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object VoiceModule {
    @Provides
    @Singleton
    fun speechRecognizer(
        @ApplicationContext context: Context,
        manager: ModelManager,
    ): SpeechRecognitionProvider =
        WhisperRecognitionProvider(
            context,
            encoderFile = { manager.installedFile("whisper-base-en-encoder") },
            decoderFile = { manager.installedFile("whisper-base-en-decoder") },
        )
}
