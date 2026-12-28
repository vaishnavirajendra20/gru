package com.gru.app.di

import com.gru.app.OpenedNotebookStore
import com.gru.app.core.model.OpenedNotebooks
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface HomeModule {
    @Binds
    fun openedNotebooks(store: OpenedNotebookStore): OpenedNotebooks
}
