package com.gru.app

import android.net.Uri
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gru.app.core.assessment.Grader
import com.gru.app.core.assessment.ModelJudge
import com.gru.app.core.assessment.memoriesOf
import com.gru.app.core.backup.BackupService
import com.gru.app.core.ingestion.ImportRequest
import com.gru.app.core.memory.LearningMemory
import com.gru.app.core.model.ActionRequest
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.DiagramType
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.HelpMove
import com.gru.app.core.model.NoteBlock
import com.gru.app.core.model.NotePage
import com.gru.app.core.model.Notebook
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.ReadingProgress
import com.gru.app.core.model.RetrievalScope
import com.gru.app.core.model.SearchFilter
import com.gru.app.core.model.SourceRef
import com.gru.app.core.model.StudyAction
import com.gru.app.core.model.TestAnswer
import com.gru.app.core.model.TestAttempt
import com.gru.app.core.model.TestConfig
import com.gru.app.core.model.TestSource
import com.gru.app.core.modelmanager.ModelState
import com.gru.app.core.retrieval.GroundedResult
import com.gru.app.core.teaching.ActionContext
import com.gru.app.core.teaching.result
import com.gru.app.core.voice.SpeechText
import com.gru.app.debug.Workbench
import com.gru.app.feature.diagram.Wanted
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

private const val TAG = "WEEK"
private const val WAIT = 420_000L
private const val MODEL_ID = "qwen3-0.6b-int8"
private val BOOKS =
    mapOf(
        "Week mechanics" to
            "# Motion\n\n" +
            "Inertia is the tendency of a body to resist any change in its state of rest or of uniform motion. " +
            "Mass is a measure of the inertia of a body.\n\n" +
            "Momentum is the product of the mass of a body and its velocity. " +
            "The total momentum of an isolated system stays constant.\n\n" +
            "Work is done when a force moves its point of application in the direction of the force. " +
            "Power is the rate at which work is done.\n",
        "Week optics" to
            "# Light\n\n" +
            "Refraction is the change in direction of light when it passes from one medium into another. " +
            "Light bends towards the normal when it enters a denser medium.\n\n" +
            "Reflection is the return of light from a surface. " +
            "The angle of reflection is equal to the angle of incidence.\n",
    )

/**
 * A scripted week of one student (plan T11.1.3), through the app's own wired objects, on a device in airplane mode:
 * import two books, read, ask, write, say, draw, be tested, revise and back up. With the tutor model at
 * /data/local/tmp/gru-model.litertlm the answers come from it; without, the same steps run on what needs no model.
 * What is recognised from ink and from sound has its own tests; here the recognised words go in.
 */
@RunWith(AndroidJUnit4::class)
class StudentWeekTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val app = EntryPointAccessors.fromApplication(context, Workbench::class.java)
    private val ids = mutableMapOf<String, String>()

    private fun said(line: String) {
        Log.i(TAG, line)
    }

    @Test
    fun aWeekOfStudyHoldsTogetherOffline() {
        runBlocking {
            withTimeout(WAIT) {
                val model = loadModel()
                importBooks()
                val answer = readAndAsk(model)
                sayIt(answer)
                writeAndCheck()
                draw()
                sitATest()
                revise()
                backUp()
            }
        }
    }

    private suspend fun loadModel(): Boolean {
        val file = File("/data/local/tmp/gru-model.litertlm")
        if (!file.canRead()) return false.also { said("model: absent") }
        app.models().refresh().join()
        app.models().acceptLicence(MODEL_ID).join()
        app.models().import(MODEL_ID) { file.inputStream() }.join()
        app.models().load(MODEL_ID, anyway = true).join()
        val state =
            app
                .models()
                .models.value
                .first { it.model.asset.id == MODEL_ID }
        assertEquals("the tutor model did not load: ${state.error}", ModelState.Loaded, state.state)
        said("model: loaded")
        return true
    }

    /** Monday: two files of the student's own are imported and read into passages. */
    private suspend fun importBooks() {
        val folder = File(context.cacheDir, "week").apply { mkdirs() }
        val requests =
            BOOKS.map { (name, text) ->
                val file = File(folder, "$name.md").apply { writeText(text) }
                ImportRequest(file.name, listOf(Uri.fromFile(file).toString()))
            }
        app.importer().import(requests).join()
        while (ids.size < BOOKS.size) {
            app.documents().documents().forEach { document ->
                val name = BOOKS.keys.firstOrNull { document.title.startsWith(it) }
                if (name != null && document.state == DocumentState.READY) ids[name] = document.id
            }
            delay(POLL)
        }
        said("imported: ${ids.size} files")
    }

    /** Tuesday: a page is opened, a passage explained, and the reading is remembered. */
    private suspend fun readAndAsk(model: Boolean): String {
        val id = ids.getValue("Week mechanics")
        val passage =
            app
                .documents()
                .pages(id)
                .first()
                .text
        app.feed().save(ReadingProgress(id, 1, System.currentTimeMillis()))
        val request =
            ActionRequest(
                StudyAction.ASK,
                SourceRef(id, "Week mechanics", 1, listOf(0)),
                "momentum",
                passage,
                question = "What is momentum?",
            )
        val result = app.dispatcher().result(ActionContext(request, RetrievalScope.of(id)))
        said("asked: ${result.javaClass.simpleName}")
        assertTrue("the request failed: $result", result !is GroundedResult.Failed || !model)
        val calculated = app.dispatcher().result(ActionContext(request.copy(question = "What is 12 * 4?"), RetrievalScope.of(id)))
        assertTrue("not calculated: $calculated", calculated is GroundedResult.Calculated)
        return (result as? GroundedResult.Answered)?.text ?: passage
    }

    /** The answer as it would be spoken: no citation marks left in it. */
    private fun sayIt(answer: String) {
        val spoken = SpeechText.prepare(answer)
        said("spoken: ${spoken.length} characters")
        assertTrue(spoken.isNotBlank() && !spoken.contains("[S"))
    }

    /** Wednesday: working written on a notebook page is checked, and the page is found again by its words. */
    private suspend fun writeAndCheck() {
        val book = Notebook("week-book", "Week notes")
        val page = NotePage("week-page", book.id, 0, "Equations")
        app.notebooks().save(book)
        app.notebooks().save(page)
        app.noteBlocks().save(listOf(NoteBlock("week-block", page.id, 0, BlockKind.TEXT, "2x + 3 = 11 so 2x = 14")))
        assertTrue("the page is not found by its words", app.notebooks().search("2x = 14").isNotEmpty())
        val id = ids.getValue("Week mechanics")
        val request =
            ActionRequest(
                StudyAction.ASK,
                SourceRef(id, "Week mechanics", 1, listOf(0)),
                "2x + 3 = 11",
                "",
                question = "Solve 2x + 3 = 11",
                help = HelpMove.CHECK,
                tried = "2x = 14",
            )
        val result = app.dispatcher().result(ActionContext(request, RetrievalScope.of(id)))
        said("checked: $result")
        assertEquals("the slip was not found: $result", "2x = 14", (result as? GroundedResult.Diagnosed)?.finding?.location)
    }

    /** Thursday: a diagram of one book, every part of which points at a passage that exists. */
    private suspend fun draw() {
        val id = ids.getValue("Week mechanics")
        val built = app.diagramMaker().make(Wanted(id, DiagramType.MIND_MAP))
        assertNotNull("no diagram could be drawn", built)
        val chunks =
            app
                .chunks()
                .passages(SearchFilter(documents = setOf(id)), MOST)
                .map { it.chunk.id }
                .toSet()
        val linked = built!!.diagram.nodes.flatMap { it.sources }
        said("diagram: ${built.diagram.nodes.size} nodes, ${linked.size} source links")
        assertTrue(linked.isNotEmpty() && linked.all { it.chunkId in chunks })
    }

    /** Friday: a test from both books, one answer wrong on purpose, marked and kept in the Testbook. */
    private suspend fun sitATest() {
        val config =
            TestConfig(
                ids.values.map { TestSource(it) },
                QUESTIONS,
                setOf(QuestionType.MCQ, QuestionType.TRUE_FALSE),
            )
        val test = app.testFactory().make(config) {}
        assertNotNull("no test could be made", test)
        val attempt = TestAttempt(UUID.randomUUID().toString(), test!!.id, System.currentTimeMillis())
        app.tests().save(attempt)
        test.questions.forEachIndexed { index, question ->
            val right = question.correct ?: 0
            val choice = if (index == 0) (right + 1) % question.options.size.coerceAtLeast(2) else right
            val text = if (question.type == QuestionType.TRUE_FALSE) question.options.getOrElse(choice) { "" } else ""
            app.tests().saveAnswer(attempt.id, TestAnswer(question.id, text, choice))
        }
        app.tests().save(attempt.copy(submittedAt = System.currentTimeMillis()))
        val grader = Grader(ModelJudge(app.generator()))
        val answered = app.tests().attempt(attempt.id)!!
        test.questions.forEach { question ->
            val answer = answered.answers.first { it.questionId == question.id }
            app.tests().saveEvaluation(attempt.id, grader.grade(question, answer))
        }
        val marked = app.tests().attempt(attempt.id)!!
        said("test: ${test.questions.size} questions, ${marked.marks}/${marked.outOf}")
        assertTrue(marked.submittedAt != null && marked.evaluations.size == test.questions.size)
        val memory = LearningMemory(app.memories())
        memoriesOf(test, marked).forEach { memory.remember(it) }
    }

    /** Saturday: what was read, asked and tested has become evidence, and there is something to revise. */
    private suspend fun revise() {
        app.learning().refresh()
        val evidence = app.learning().store.evidence()
        val cards = app.learning().store.items()
        val plan = app.learning().practice(System.currentTimeMillis())
        said("learning: ${evidence.size} pieces of evidence, ${cards.size} cards, plan ${plan != null}")
        assertTrue(evidence.isNotEmpty() && cards.isNotEmpty())
        assertNotNull("nothing to practise", plan)
    }

    /** Sunday: everything is put in one backup file. */
    private fun backUp() {
        val out = ByteArrayOutputStream()
        val record = BackupService(context).export(out, "a week of work")
        said("backup: ${out.size()} bytes, ${record.files} files")
        assertTrue(out.size() > 0 && record.files > 0)
    }

    private companion object {
        const val POLL = 500L
        const val QUESTIONS = 4
        const val MOST = 100
    }
}
