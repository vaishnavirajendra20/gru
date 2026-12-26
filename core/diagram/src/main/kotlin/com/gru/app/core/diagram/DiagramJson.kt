package com.gru.app.core.diagram

import com.gru.app.core.model.Diagram
import com.gru.app.core.model.DiagramEdge
import com.gru.app.core.model.DiagramNode
import com.gru.app.core.model.DiagramSource
import com.gru.app.core.model.DiagramType
import com.gru.app.core.model.NodeType
import com.gru.app.core.model.Origin
import com.gru.app.core.model.Point
import com.gru.app.core.model.Relation
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put

/** The version of the saved form (`docs/data/diagram.schema.json`). */
const val DIAGRAM_FORMAT = 1

/** A diagram as text, to keep and to hand to the student. */
object DiagramJson {
    private val pretty = Json { prettyPrint = true }

    fun write(diagram: Diagram): String =
        pretty.encodeToString(
            JsonObject.serializer(),
            buildJsonObject {
                put("format", DIAGRAM_FORMAT)
                put("id", diagram.id)
                put("type", diagram.type.name)
                put("title", diagram.title)
                diagram.documentId?.let { put("documentId", it) }
                put("createdAt", diagram.createdAtEpochMs)
                put("updatedAt", diagram.updatedAtEpochMs)
                put("nodes", JsonArray(diagram.nodes.map(::node)))
                put("edges", JsonArray(diagram.edges.map(::edge)))
            },
        )

    /** Null when the text is not a diagram this version can read. */
    fun read(text: String): Diagram? =
        runCatching {
            val root = Json.parseToJsonElement(text).jsonObject
            if (root.getValue("format").jsonPrimitive.int != DIAGRAM_FORMAT) return null
            Diagram(
                id = root.text("id"),
                type = DiagramType.valueOf(root.text("type")),
                title = root.text("title"),
                nodes = root.objects("nodes").map(::readNode),
                edges = root.objects("edges").map(::readEdge),
                documentId = root.optional("documentId"),
                createdAtEpochMs = root.getValue("createdAt").jsonPrimitive.long,
                updatedAtEpochMs = root.getValue("updatedAt").jsonPrimitive.long,
            )
        }.getOrNull()

    private fun node(node: DiagramNode) =
        buildJsonObject {
            put("id", node.id)
            put("label", node.label)
            put("type", node.type.name)
            node.explanation?.let { put("explanation", it) }
            put("origin", node.origin.name)
            node.at?.let {
                put("x", it.x)
                put("y", it.y)
            }
            put("collapsed", node.collapsed)
            sources(node.sources)
        }

    private fun edge(edge: DiagramEdge) =
        buildJsonObject {
            put("id", edge.id)
            put("from", edge.from)
            put("to", edge.to)
            put("relation", edge.relation.name)
            put("label", edge.label)
            put("directed", edge.directed)
            put("origin", edge.origin.name)
            sources(edge.sources)
        }

    private fun JsonObjectBuilder.sources(sources: List<DiagramSource>) {
        put(
            "sources",
            JsonArray(
                sources.map {
                    buildJsonObject {
                        put("documentId", it.documentId)
                        put("page", it.page)
                        put("chunkId", it.chunkId)
                        put("quote", it.quote)
                    }
                },
            ),
        )
    }

    private fun readNode(node: JsonObject) =
        DiagramNode(
            id = node.text("id"),
            label = node.text("label"),
            type = NodeType.valueOf(node.text("type")),
            explanation = node.optional("explanation"),
            sources = readSources(node),
            origin = Origin.valueOf(node.text("origin")),
            at = node["x"]?.let { Point(it.jsonPrimitive.float, node.getValue("y").jsonPrimitive.float) },
            collapsed = node.getValue("collapsed").jsonPrimitive.boolean,
        )

    private fun readEdge(edge: JsonObject) =
        DiagramEdge(
            id = edge.text("id"),
            from = edge.text("from"),
            to = edge.text("to"),
            relation = Relation.valueOf(edge.text("relation")),
            label = edge.text("label"),
            directed = edge.getValue("directed").jsonPrimitive.boolean,
            sources = readSources(edge),
            origin = Origin.valueOf(edge.text("origin")),
        )

    private fun readSources(owner: JsonObject) =
        owner.objects("sources").map {
            DiagramSource(it.text("documentId"), it.getValue("page").jsonPrimitive.int, it.text("chunkId"), it.text("quote"))
        }

    private fun JsonObject.text(name: String) = getValue(name).jsonPrimitive.content

    private fun JsonObject.optional(name: String) = (get(name) as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.objects(name: String) = getValue(name).jsonArray.map { it.jsonObject }
}
