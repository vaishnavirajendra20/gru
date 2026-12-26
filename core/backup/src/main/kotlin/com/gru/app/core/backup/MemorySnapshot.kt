package com.gru.app.core.backup

import com.gru.app.core.model.MemoryRecord
import org.json.JSONArray
import org.json.JSONObject

/**
 * What is remembered, as readable JSON, for the student to keep or read elsewhere (T10.1.5). It is an export only:
 * the database stays the one source of truth and nothing reads this back.
 */
object MemorySnapshot {
    fun write(
        records: List<MemoryRecord>,
        createdAt: Long,
    ): String {
        val remembered =
            records.map { record ->
                JSONObject()
                    .put("kind", record.about.category.name)
                    .put("about", record.about.key)
                    .put("value", record.about.value)
                    .put("howKnown", record.about.provenance.name)
                    .put("from", record.about.source)
                    .put("firstSaid", record.createdAt)
                    .put("lastConfirmed", record.confirmedAt)
                    .put("times", record.times)
            }
        return JSONObject().put("created", createdAt).put("remembered", JSONArray(remembered)).toString(2)
    }
}
