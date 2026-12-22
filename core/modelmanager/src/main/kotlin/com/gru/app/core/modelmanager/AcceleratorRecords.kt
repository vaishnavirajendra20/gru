package com.gru.app.core.modelmanager

import com.gru.app.core.model.Accelerator
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea

internal data class AcceleratorRecord(
    val environment: String,
    val chosen: Accelerator? = null,
    val trying: Accelerator? = null,
    val failed: Set<Accelerator> = emptySet(),
)

/** What was learnt about accelerators for each model, one small file beside it. */
internal class AcceleratorRecords(
    private val store: FileStore,
) {
    /** A record from another environment is forgotten. One still marked "trying" crashed the app. */
    fun read(
        modelId: String,
        environment: String,
    ): AcceleratorRecord {
        val file = store.resolve(StorageArea.MODELS, path(modelId))
        val lines = if (file.isFile) file.readText().split('\n') else emptyList()
        if (lines.size < LINES || lines[0] != environment) return AcceleratorRecord(environment)
        val crashed = parse(lines[2])
        return AcceleratorRecord(
            environment,
            chosen = parse(lines[1]),
            failed = lines[3].split(',').mapNotNull(::parse).toSet() + listOfNotNull(crashed),
        )
    }

    fun write(
        modelId: String,
        record: AcceleratorRecord,
    ) {
        val text =
            listOf(
                record.environment,
                record.chosen?.name.orEmpty(),
                record.trying?.name.orEmpty(),
                record.failed.joinToString(",") { it.name },
            ).joinToString("\n")
        // A lost record only means trying again, so a failed write is not an error.
        store.write(StorageArea.MODELS, path(modelId), text.byteInputStream())
    }

    private fun parse(name: String): Accelerator? = Accelerator.entries.firstOrNull { it.name == name }

    private fun path(modelId: String) = "$modelId/accelerator"

    private companion object {
        const val LINES = 4
    }
}
