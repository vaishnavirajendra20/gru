package com.gru.app

import android.content.Context
import com.gru.app.core.database.StudyTimeStore
import com.gru.app.ui.common.StudyClock
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object StudyModule {
    @Provides
    @Singleton
    fun studyTimeStore(
        @ApplicationContext context: Context,
    ): StudyTimeStore = StudyTimeStore.open(context)
}

/** Writes down the time studied, on the day it is where the student is. */
@Singleton
class StudyRecorder
    @Inject
    constructor(
        private val store: StudyTimeStore,
    ) {
        // Outlives the screen that was being left.
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        val clock =
            StudyClock { seconds ->
                val day = LocalDate.now().toEpochDay()
                scope.launch { runCatching { store.add(day, seconds) } }
            }
    }
