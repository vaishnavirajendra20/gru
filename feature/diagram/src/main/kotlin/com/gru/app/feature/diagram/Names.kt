package com.gru.app.feature.diagram

import com.gru.app.core.model.DiagramEdge
import com.gru.app.core.model.DiagramType
import com.gru.app.core.model.Relation

internal fun DiagramType.nameRes(): Int =
    when (this) {
        DiagramType.MIND_MAP -> R.string.diagram_mind_map
        DiagramType.CONCEPT_MAP -> R.string.diagram_concept_map
        DiagramType.FLOWCHART -> R.string.diagram_flowchart
        DiagramType.CAUSE_EFFECT -> R.string.diagram_cause_effect
        DiagramType.COMPARISON -> R.string.diagram_comparison
        DiagramType.TIMELINE -> R.string.diagram_timeline
    }

internal fun Relation.nameRes(): Int =
    when (this) {
        Relation.IS_A -> R.string.relation_is_a
        Relation.PART_OF -> R.string.relation_part_of
        Relation.CAUSES -> R.string.relation_causes
        Relation.PRECEDES -> R.string.relation_precedes
        Relation.COMPARES -> R.string.relation_compares
        Relation.DEPENDS_ON -> R.string.relation_depends_on
        Relation.HAS -> R.string.relation_has
        Relation.RELATED -> R.string.relation_related
    }

/** The words on a link: what was written for it, else its kind. A plain branch has none. */
internal fun linkWords(
    edge: DiagramEdge,
    text: (Int) -> String,
): String =
    edge.label.ifEmpty {
        if (edge.relation == Relation.HAS || edge.relation == Relation.PRECEDES) "" else text(edge.relation.nameRes())
    }
