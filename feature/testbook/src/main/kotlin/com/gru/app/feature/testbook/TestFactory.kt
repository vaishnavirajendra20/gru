package com.gru.app.feature.testbook

import com.gru.app.core.aiapi.WritingModel
import com.gru.app.core.assessment.QuestionWriter
import com.gru.app.core.assessment.evidence
import com.gru.app.core.assessment.paperMinutes
import com.gru.app.core.assessment.pastPaper
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.ChunkContext
import com.gru.app.core.database.DocumentStore
import com.gru.app.core.database.TestStore
import com.gru.app.core.model.QuestionSource
import com.gru.app.core.model.TestConfig
import com.gru.app.core.model.TestMode
import com.gru.app.core.model.TestPaper
import com.gru.app.core.reliability.StructuredGenerator
import javax.inject.Inject

/** Makes a test from a request and saves it; null when the choice holds nothing that can be asked. */
class TestFactory
    @Inject
    constructor(
        private val documents: DocumentStore,
        private val passages: ChunkContext,
        private val tests: TestStore,
        private val generator: StructuredGenerator,
        private val writer: WritingModel,
        private val ids: IdGenerator,
    ) {
        suspend fun make(
            config: TestConfig,
            onProgress: (Int) -> Unit,
        ): TestPaper? {
            val titles = documents.documents().associate { it.id to it.title }
            val test =
                if (config.mode == TestMode.PAST_PAPER) {
                    fromPaper(config, titles)
                } else {
                    val plan = evidence(config) { filter, limit -> passages.passages(filter, limit) }
                    val written = writer.use { QuestionWriter(generator).write(config, plan, onProgress) }
                    val title = config.sources.mapNotNull { titles[it.documentId] }.joinToString()
                    TestPaper(ids.newId(), title, config, written.questions, System.currentTimeMillis())
                }
            return test?.takeIf { it.questions.isNotEmpty() }?.also { tests.add(it) }
        }

        private suspend fun text(documentId: String) = documents.pages(documentId).joinToString("\n") { it.text }

        private suspend fun fromPaper(
            config: TestConfig,
            titles: Map<String, String>,
        ): TestPaper? {
            val paperId = config.paperId ?: return null
            val paper = text(paperId)
            val title = titles[paperId].orEmpty()
            val questions = pastPaper(paper, config.schemeId?.let { text(it) }, QuestionSource(paperId, title, 1, ""))
            val timed = config.copy(minutes = config.minutes ?: paperMinutes(paper))
            return TestPaper(ids.newId(), title, timed, questions, System.currentTimeMillis())
        }
    }
