package com.gru.app.core.ingestion

import com.gru.app.core.model.Concept
import com.gru.app.core.model.ConceptKind
import com.gru.app.core.model.DocumentElement
import com.gru.app.core.model.DocumentSection
import com.gru.app.core.model.DocumentStructure
import com.gru.app.core.model.ElementType
import com.gru.app.core.model.HeadingSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** `structure.json` holds the sections and elements; `document_summary.json` what was extracted from them. */
internal object StructureFiles {
    fun structure(value: DocumentStructure): String =
        buildJsonObject {
            put("producer", value.producer)
            putJsonArray("sections") {
                value.sections.forEach { s ->
                    addJsonObject {
                        put("id", s.id)
                        put("parent", s.parent)
                        put("level", s.level)
                        put("title", s.title)
                        put("startPage", s.startPage)
                        put("endPage", s.endPage)
                        put("source", s.source.name)
                    }
                }
            }
            putJsonArray("elements") {
                value.elements.forEach { e ->
                    addJsonObject {
                        put("page", e.page)
                        put("type", e.type.name)
                        put("text", e.text)
                        put("section", e.section)
                    }
                }
            }
        }.toString()

    fun summary(value: DocumentStructure): String =
        buildJsonObject {
            put("producer", value.producer)
            put("aiDerived", value.aiDerived)
            putJsonArray("concepts") {
                value.concepts.forEach { c ->
                    addJsonObject {
                        put("kind", c.kind.name)
                        put("term", c.term)
                        put("text", c.text)
                        put("page", c.page)
                    }
                }
            }
        }.toString()

    /** Throws on anything unexpected; the caller then rebuilds. */
    fun read(
        structure: String,
        summary: String,
    ): DocumentStructure {
        val root = Json.parseToJsonElement(structure).jsonObject
        val notes = Json.parseToJsonElement(summary).jsonObject
        return DocumentStructure(
            sections =
                root.objects("sections").map {
                    DocumentSection(
                        it.number("id"),
                        it.optional("parent"),
                        it.number("level"),
                        it.text("title"),
                        it.number("startPage"),
                        it.number("endPage"),
                        HeadingSource.valueOf(it.text("source")),
                    )
                },
            elements =
                root.objects("elements").map {
                    DocumentElement(it.number("page"), ElementType.valueOf(it.text("type")), it.text("text"), it.optional("section"))
                },
            concepts =
                notes.objects("concepts").map {
                    Concept(ConceptKind.valueOf(it.text("kind")), it.text("term"), it.text("text"), it.number("page"))
                },
            producer = root.text("producer"),
            aiDerived = notes.getValue("aiDerived").jsonPrimitive.boolean,
        )
    }

    private fun JsonObject.objects(key: String) = getValue(key).jsonArray.map { it.jsonObject }

    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content

    private fun JsonObject.number(key: String) = getValue(key).jsonPrimitive.int

    private fun JsonObject.optional(key: String) = getValue(key).jsonPrimitive.intOrNull
}
