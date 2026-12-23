package com.gru.app.di

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.gru.app.core.retrieval.EmbeddingIndexer
import com.gru.app.core.retrieval.IndexStatus
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

private const val NAME = "embedding-index"

/** Finishes the vectors that were put off for heat or battery, once the battery is no longer low. */
@HiltWorker
class IndexWorker
    @AssistedInject
    constructor(
        @Assisted appContext: Context,
        @Assisted params: WorkerParameters,
        private val indexer: EmbeddingIndexer,
    ) : CoroutineWorker(appContext, params) {
        override suspend fun doWork(): Result {
            indexer.update().join()
            return if (indexer.status.value is IndexStatus.Paused) Result.retry() else Result.success()
        }

        companion object {
            fun enqueue(context: Context) {
                val request =
                    OneTimeWorkRequestBuilder<IndexWorker>()
                        .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                        .build()
                WorkManager.getInstance(context).enqueueUniqueWork(NAME, ExistingWorkPolicy.KEEP, request)
            }
        }
    }
