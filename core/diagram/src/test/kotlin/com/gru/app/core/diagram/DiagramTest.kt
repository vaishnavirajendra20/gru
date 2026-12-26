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
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class DiagramTest {
    private val root = generateSequence(File(".").absoluteFile) { it.parentFile }.first { File(it, "datasets").isDirectory }

    private fun passages(document: String) =
        File(root, "datasets/seed-docs/v1/documents/$document.md")
            .readText()
            .split("\n\n")
            .filterNot { it.startsWith("#") }
            .mapIndexed { index, text -> Passage(document, 1, "$document-$index", text.trim()) }

    private fun passage(text: String) = Passage("d", 1, "c", text)

    private val source = DiagramSource("d", 1, "c", "Heat causes expansion.")

    private fun two(edge: DiagramEdge) =
        Diagram("x", DiagramType.CONCEPT_MAP, "T", listOf(DiagramNode("a", "A"), DiagramNode("b", "B")), listOf(edge))

    @Test
    fun `every kind built from real documents passes the checks`() {
        val documents = File(root, "datasets/seed-docs/v1/documents").list().orEmpty().map { it.removeSuffix(".md") }
        var built = 0
        documents.forEach { document ->
            val passages = passages(document)
            val chunks = passages.map { it.chunkId }.toSet()
            val extraction = Extractor.read(passages)
            DiagramType.entries.forEach { type ->
                val made = Builders.build(type, document, passages, extraction, "atom" to "bond") ?: return@forEach
                built++
                assertEquals("$document $type", emptyList<String>(), problems(made.diagram, chunks))
                assertEquals("$document $type", emptyList<Unsupported>(), audit(made.diagram))
            }
        }
        assertTrue(built > documents.size)
    }

    @Test
    fun `a title heading over other headings is the middle and is not repeated`() {
        val pieces =
            listOf(
                Passage("d", 1, "c1", "An atom is the smallest part of an element.", listOf("Atoms and bonding")),
                Passage("d", 1, "c2", "A covalent bond is a shared pair of electrons.", listOf("Atoms and bonding", "Bonds")),
            )
        val map = Builders.build(DiagramType.MIND_MAP, "atoms-bonding", pieces, Extractor.read(pieces))!!.diagram
        assertEquals("Atoms and bonding", map.nodes.first().label)
        assertEquals(1, map.nodes.count { it.label.startsWith("Atoms") && "bonding" in it.label })
    }

    @Test
    fun `written steps become a flowchart with a choice`() {
        val text =
            "First, weigh the flask. Then add water. " +
                "If the solid dissolves, filter it; otherwise heat it. Finally, record the mass."
        val passages = listOf(passage(text))
        val made = Builders.build(DiagramType.FLOWCHART, "Lab", passages, Extractor.read(passages))!!.diagram
        assertEquals(emptyList<String>(), problems(made))
        assertEquals(1, made.nodes.count { it.type == NodeType.DECISION })
        assertEquals(
            setOf("yes", "no"),
            made.edges
                .map { it.label }
                .filter { it.isNotEmpty() }
                .toSet(),
        )
        // Every step can reach the end.
        val end = made.nodes.first { it.type == NodeType.END }.id
        assertTrue(made.nodes.filter { it.id != end }.all { node -> made.edges.any { it.from == node.id } })
    }

    @Test
    fun `a process that stops half way is refused`() {
        val start = DiagramNode("a", "Start", NodeType.START)
        val step = DiagramNode("b", "Heat", NodeType.STEP)
        val end = DiagramNode("c", "End", NodeType.END)
        val link = DiagramEdge("e", "a", "b", Relation.PRECEDES, sources = listOf(source))
        val chart = Diagram("x", DiagramType.FLOWCHART, "T", listOf(start, step, end), listOf(link))
        assertTrue(problems(chart).any { "nowhere" in it })
        assertEquals(emptyList<String>(), problems(chart.copy(edges = listOf(link, link.copy(id = "f", from = "b", to = "c")))))
    }

    @Test
    fun `a process is followed from one piece of the file into the next`() {
        val pieces = listOf(passage("First, weigh it. Then heat it."), Passage("d", 1, "c2", "Finally, weigh it again."))
        assertEquals(3, Sequences.steps(pieces).size)
    }

    @Test
    fun `dated sentences become a timeline in order`() {
        val passages = listOf(passage("Rutherford found the nucleus in 1911. Thomson found the electron in 1897."))
        val made = Builders.build(DiagramType.TIMELINE, "Atoms", passages, Extractor.read(passages))!!.diagram
        assertTrue(
            made.nodes
                .first()
                .label
                .startsWith("1897"),
        )
        assertEquals(emptyList<String>(), problems(made))
    }

    @Test
    fun `a claimed cause needs causal wording`() {
        val cause = DiagramEdge("e", "a", "b", Relation.CAUSES, sources = listOf(source.copy(quote = "A goes with B.")))
        assertTrue(problems(two(cause)).any { "cause" in it })
        assertEquals(emptyList<String>(), problems(two(cause.copy(sources = listOf(source)))))
    }

    @Test
    fun `the audit names a link its sentence does not bear out`() {
        val wrong = DiagramEdge("e", "a", "b", Relation.PART_OF, sources = listOf(source.copy(quote = "Nothing here.")))
        val named = two(wrong).copy(nodes = listOf(DiagramNode("a", "Proton"), DiagramNode("b", "Nucleus")))
        assertEquals(listOf("the sentence names neither end"), audit(named).map { it.reason })
    }

    @Test
    fun `broken diagrams are refused`() {
        val link = DiagramEdge("e", "a", "b", Relation.RELATED, directed = false, origin = Origin.STUDENT)
        assertEquals(emptyList<String>(), problems(two(link)))
        assertTrue(problems(two(link.copy(to = "missing"))).isNotEmpty())
        assertTrue(problems(two(link.copy(to = "a"))).isNotEmpty())
        assertTrue(problems(two(link.copy(origin = Origin.SOURCE))).isNotEmpty())
        assertTrue(problems(two(link).copy(nodes = emptyList(), edges = emptyList())).isNotEmpty())
        val round = two(DiagramEdge("e", "a", "b", Relation.IS_A, origin = Origin.STUDENT))
        assertTrue(problems(round.copy(edges = round.edges + round.edges[0].copy(id = "f", from = "b", to = "a"))).isNotEmpty())
    }

    @Test
    fun `whatever links are thrown at it, a diagram that passes has no dangling ends`() {
        val random = Random(1)
        repeat(RUNS) {
            val nodes = List(random.nextInt(1, 6)) { DiagramNode("n$it", "N$it") }
            val edges =
                List(random.nextInt(0, 6)) {
                    DiagramEdge(
                        "e$it",
                        "n${random.nextInt(7)}",
                        "n${random.nextInt(7)}",
                        Relation.entries.random(random),
                        origin = Origin.STUDENT,
                    )
                }
            val diagram = Diagram("x", DiagramType.entries.random(random), "T", nodes, edges)
            if (problems(diagram).isEmpty()) {
                val ids = nodes.map { it.id }.toSet()
                assertTrue(edges.all { it.from in ids && it.to in ids && it.from != it.to })
            }
        }
    }

    @Test
    fun `saving and reading a diagram loses nothing`() {
        val diagram =
            two(DiagramEdge("e", "a", "b", Relation.CAUSES, "forms", sources = listOf(source)))
                .copy(documentId = "d", createdAtEpochMs = 5, updatedAtEpochMs = 6)
        val moved = diagram.copy(nodes = listOf(diagram.nodes[0].copy(at = Point(1.5f, -2f), collapsed = true), diagram.nodes[1]))
        assertEquals(moved, DiagramJson.read(DiagramJson.write(moved)))
        assertEquals(null, DiagramJson.read("{\"format\":2}"))
        assertEquals(null, DiagramJson.read("nonsense"))
    }

    @Test
    fun `a link the model proposes is kept only with its sentence`() {
        val passage = passage("Smoking is linked with cancer. A leaf is part of a plant.")
        val reply =
            """{"links":[
            {"from":"leaf","relation":"part_of","to":"plant","quote":"A leaf is part of a plant."},
            {"from":"smoking","relation":"causes","to":"cancer","quote":"Smoking is linked with cancer."},
            {"from":"root","relation":"part_of","to":"plant","quote":"A root is part of a plant."}]}"""
        val kept = checked(Json.parseToJsonElement(reply).jsonObject, passage)
        assertEquals(listOf(Relation.PART_OF, Relation.RELATED), kept.map { it.relation })
        assertTrue(kept.all { it.origin == Origin.AI_INFERENCE })
    }

    private companion object {
        const val RUNS = 400
    }
}
