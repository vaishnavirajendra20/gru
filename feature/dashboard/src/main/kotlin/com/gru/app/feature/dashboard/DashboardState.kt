package com.gru.app.feature.dashboard

import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.ImportJob
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.model.ReadingProgress
import com.gru.app.core.modelmanager.ModelState
import com.gru.app.core.modelmanager.ModelStatus
import com.gru.app.core.retrieval.IndexStatus

private const val RECENT = 5

/** Readers that work only with all their files. */
private val NEEDS_EVERY_FILE = setOf(ModelPurpose.READING, ModelPurpose.FORMULA, ModelPurpose.SPEECH)

/** The document to go on with. */
data class Reading(
    val id: String,
    val title: String,
    val page: Int,
    val pageCount: Int,
    /** The folder the file is kept in, with those above it; null when in none. */
    val folder: String? = null,
)

enum class Readiness { READY, ADDING, MISSING }

sealed interface DashboardState {
    data object Loading : DashboardState

    data object Failed : DashboardState

    data class Content(
        val reading: Reading? = null,
        /** The file [reading] is of, for drawing its first page. */
        val readingFile: Document? = null,
        val recent: List<Document> = emptyList(),
        val models: Map<ModelPurpose, Readiness> = emptyMap(),
        /** The company answering while a cloud model is switched on. */
        val cloud: String? = null,
        val jobs: List<ImportJob> = emptyList(),
        val index: IndexStatus = IndexStatus.Unknown,
    ) : DashboardState
}

/** [progress] is most recently opened first. */
fun dashboardOf(
    documents: List<Document>,
    jobs: List<ImportJob>,
    progress: List<ReadingProgress>,
    models: List<ModelStatus>,
    index: IndexStatus,
): DashboardState.Content {
    val ready = documents.filter { it.state == DocumentState.READY }.associateBy { it.id }
    val opened = progress.associate { it.documentId to it.openedAt }
    val last = progress.firstOrNull { it.documentId in ready }
    return DashboardState.Content(
        reading =
            last?.let {
                Reading(
                    it.documentId,
                    ready.getValue(it.documentId).title,
                    it.page,
                    ready.getValue(it.documentId).pageCount,
                )
            },
        readingFile = last?.let { ready.getValue(it.documentId) },
        recent = ready.values.sortedByDescending { opened[it.id] ?: it.createdAt }.take(RECENT),
        models = models.groupBy { it.model.asset.purpose }.mapValues { (purpose, all) -> readiness(purpose, all) },
        jobs = jobs,
        index = index,
    )
}

/** Reading a scan or an equation needs both of its models; for the others one of the choices is enough. */
private fun readiness(
    purpose: ModelPurpose,
    all: List<ModelStatus>,
): Readiness {
    val installed = all.map { it.state != ModelState.NotInstalled && it.state !is ModelState.Importing }
    val ready = if (purpose in NEEDS_EVERY_FILE) installed.all { it } else installed.any { it }
    return when {
        ready -> Readiness.READY
        all.any { it.state is ModelState.Importing } -> Readiness.ADDING
        else -> Readiness.MISSING
    }
}
