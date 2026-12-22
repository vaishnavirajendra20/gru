package com.gru.app.core.retrieval

import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.MATCH_START
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

private const val PREFIX = "seed-"

/** Runs against the bundled SQLite of the device, with one seed passage as one page. */
class KeywordSearchTest {
    @Test
    fun exactPhraseAndManyWords() =
        runBlocking {
            val phrase = retriever.search("\"distributive property\"")
            assertEquals("seed-algebra-basics" to 3, phrase.first().chunk.run { documentId to page })
            assertTrue(MATCH_START in phrase.first().snippet)
            assertEquals(0, retriever.search("\"property distributive\"").size)
        }

    @Test
    fun caseAccentsAndWordEndingsDoNotMatter() =
        runBlocking {
            val plain = retriever.search("distributive").map { it.chunk }
            assertEquals(plain, retriever.search("DISTRIBUTÍVE").map { it.chunk })
            assertEquals(
                retriever.search("equation").map { it.chunk },
                retriever.search("Equations").map { it.chunk },
            )
        }

    @Test
    fun searchCanBeLimitedToOneDocument() =
        runBlocking {
            val hits = retriever.search("number", documentId = "seed-algebra-basics")
            assertTrue(hits.isNotEmpty())
            assertTrue(hits.all { it.chunk.documentId == "seed-algebra-basics" })
        }

    @Test
    fun findsTheRightPageForTheSeedQuestions() =
        runBlocking {
            var asked = 0
            var first = 0
            var topThree = 0
            for (line in asset("questions.jsonl")) {
                if (line.getBoolean("mustAbstain")) continue
                val expected = line.getJSONArray("expectedPassageIds")
                val wanted = (0 until expected.length()).map { pageOf.getValue(expected.getString(it)) }
                val found = retriever.search(line.getString("question"), limit = 3).map { it.chunk.documentId to it.chunk.page }
                asked++
                if (found.firstOrNull() in wanted) first++
                if (found.any { it in wanted }) topThree++
            }
            println("KEYWORD_SEARCH questions=$asked first=$first top3=$topThree")
            // Floors below the measured result, to catch a regression; the measurement itself is in the report.
            assertTrue("first=$first of $asked", first * 100 >= asked * 70)
            assertTrue("top3=$topThree of $asked", topThree * 100 >= asked * 85)
        }

    companion object {
        private val context = InstrumentationRegistry.getInstrumentation().targetContext
        private val store = DocumentStore.open(context)
        private val retriever = KeywordRetriever(store)
        private val pageOf = mutableMapOf<String, Pair<String, Int>>()

        private fun asset(name: String) =
            InstrumentationRegistry
                .getInstrumentation()
                .context.assets
                .open(name)
                .bufferedReader()
                .readLines()
                .filter { it.isNotBlank() }
                .map(::JSONObject)

        @BeforeClass
        @JvmStatic
        fun load() =
            runBlocking {
                clear()
                asset("passages.jsonl").groupBy { it.getString("docId") }.forEach { (docId, passages) ->
                    val id = PREFIX + docId
                    store.insert(Document(id, docId, id, 1, 1, DocumentState.READY, passages.size, passages.size))
                    store.replaceChunks(
                        id,
                        passages.mapIndexed { i, passage ->
                            pageOf[passage.getString("id")] = id to i + 1
                            DocumentChunk(id, i + 1, i, passage.getString("title"), passage.getString("text"))
                        },
                    )
                }
            }

        @AfterClass
        @JvmStatic
        fun clear() =
            runBlocking {
                store.documents().filter { it.id.startsWith(PREFIX) }.forEach { store.delete(it.id) }
            }
    }
}
