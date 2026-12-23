package com.gru.app.core.ingestion

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

private const val DOCUMENT = "document"

private fun workName(documentId: String) = "import-$documentId"

/**
 * Runs one import as WorkManager work: the system may stop it, and starts it again later or after a restart. The
 * pipeline records failures itself, so the work always ends well.
 */
@HiltWorker
class ImportWorker
    @AssistedInject
    constructor(
        @Assisted appContext: Context,
        @Assisted params: WorkerParameters,
        private val pipeline: ImportPipeline,
    ) : CoroutineWorker(appContext, params) {
        override suspend fun doWork(): Result {
            inputData.getString(DOCUMENT)?.let { pipeline.run(it) }
            return Result.success()
        }
    }

class WorkImportScheduler(
    private val context: Context,
) : ImportScheduler {
    override fun enqueue(documentId: String) {
        val request =
            OneTimeWorkRequestBuilder<ImportWorker>()
                .setInputData(workDataOf(DOCUMENT to documentId))
                .build()
        WorkManager.getInstance(context).enqueueUniqueWork(workName(documentId), ExistingWorkPolicy.KEEP, request)
    }

    override fun cancel(documentId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(documentId))
    }
}
