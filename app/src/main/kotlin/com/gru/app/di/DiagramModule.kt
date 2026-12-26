package com.gru.app.di

import android.content.Context
import com.gru.app.core.diagram.DiagramStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DiagramModule {
    @Provides
    @Singleton
    fun diagramStore(
        @ApplicationContext context: Context,
    ): DiagramStore = DiagramStore(File(context.filesDir, "diagrams"))
}
