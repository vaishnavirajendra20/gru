package com.gru.app.core.diagram

import com.gru.app.core.model.Diagram
import com.gru.app.core.model.DiagramType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

class LayoutTest {
    private val root = generateSequence(File(".").absoluteFile) { it.parentFile }.first { File(it, "datasets").isDirectory }

    private fun diagrams(): List<Diagram> =
        File(root, "datasets/seed-docs/v1/documents").listFiles().orEmpty().flatMap { file ->
            val passages =
                file
                    .readText()
                    .split("\n\n")
                    .filterNot { it.startsWith("#") }
                    .mapIndexed { index, text -> Passage(file.name, 1, "c$index", text.trim()) }
            val extraction = Extractor.read(passages)
            DiagramType.entries.mapNotNull { Builders.build(it, file.name, passages, extraction)?.diagram }
        }

    @Test
    fun `no two boxes overlap and the same diagram comes out the same`() {
        diagrams().forEach { diagram ->
            val boxes = layout(diagram)
            assertEquals(diagram.nodes.size, boxes.size)
            assertEquals(boxes, layout(diagram))
            boxes.forEachIndexed { i, a ->
                boxes.drop(i + 1).forEach { b ->
                    val apart =
                        abs(a.center.x - b.center.x) >= (a.width + b.width) / 2 ||
                            abs(a.center.y - b.center.y) >= (a.height + b.height) / 2
                    assertTrue("${diagram.type} ${diagram.title}: ${a.node.label} on ${b.node.label}", apart)
                }
            }
        }
    }

    @Test
    fun `a collapsed branch hides what is under it`() {
        val map = diagrams().first { it.type == DiagramType.MIND_MAP }
        val closed = map.copy(nodes = listOf(map.nodes.first().copy(collapsed = true)) + map.nodes.drop(1))
        assertEquals(setOf(map.nodes.first().id), visible(closed))
    }

    @Test
    fun `saved diagrams come back and can be deleted`() {
        val folder = File("build/diagram-store-test").apply { deleteRecursively() }
        val store = DiagramStore(folder)
        val diagram = diagrams().first().copy(id = "one", updatedAtEpochMs = 1)
        store.save(diagram)
        store.save(diagram.copy(id = "two", updatedAtEpochMs = 2))
        assertEquals(listOf("two", "one"), store.list().map { it.id })
        assertEquals(diagram, store.load("one"))
        store.delete("one")
        assertEquals(null, store.load("one"))
    }
}
