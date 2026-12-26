package com.gru.app.core.model

/** How two ideas of a diagram are linked. [RELATED] is all that is said where nothing stronger is shown. */
enum class Relation { IS_A, PART_OF, CAUSES, PRECEDES, COMPARES, DEPENDS_ON, HAS, RELATED }

/** Who says so: the file in words, the app's own guess, or the student. */
enum class Origin { SOURCE, AI_INFERENCE, STUDENT }

enum class DiagramType { MIND_MAP, CONCEPT_MAP, FLOWCHART, CAUSE_EFFECT, COMPARISON, TIMELINE }

enum class NodeType { TOPIC, IDEA, STEP, DECISION, START, END, ATTRIBUTE }

/** Where something was read: [quote] is the sentence of the file that says it. */
data class DiagramSource(
    val documentId: String,
    val page: Int,
    val chunkId: String,
    val quote: String,
)

/** Where the student or the layout put a node, in the diagram's own units. */
data class Point(
    val x: Float,
    val y: Float,
)

data class DiagramNode(
    val id: String,
    val label: String,
    val type: NodeType = NodeType.IDEA,
    val explanation: String? = null,
    val sources: List<DiagramSource> = emptyList(),
    val origin: Origin = Origin.SOURCE,
    /** Set once the student has moved it; otherwise the layout decides. */
    val at: Point? = null,
    val collapsed: Boolean = false,
)

data class DiagramEdge(
    val id: String,
    val from: String,
    val to: String,
    val relation: Relation,
    val label: String = "",
    val directed: Boolean = true,
    val sources: List<DiagramSource> = emptyList(),
    val origin: Origin = Origin.SOURCE,
)

data class Diagram(
    val id: String,
    val type: DiagramType,
    val title: String,
    val nodes: List<DiagramNode> = emptyList(),
    val edges: List<DiagramEdge> = emptyList(),
    val documentId: String? = null,
    val createdAtEpochMs: Long = 0,
    val updatedAtEpochMs: Long = 0,
)
