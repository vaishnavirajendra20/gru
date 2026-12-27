package com.gru.app.di

import android.content.Context
import androidx.core.content.edit
import com.gru.app.core.aiapi.WritingModel
import com.gru.app.core.common.ContentFreeLogger
import com.gru.app.core.database.AttemptStore
import com.gru.app.core.database.ChunkContext
import com.gru.app.core.database.MemoryStore
import com.gru.app.core.database.OutcomeStore
import com.gru.app.core.learning.Learning
import com.gru.app.core.memory.LearningMemory
import com.gru.app.core.model.SearchHit
import com.gru.app.core.model.SessionChats
import com.gru.app.core.model.StudyAction
import com.gru.app.core.reliability.StructuredGenerator
import com.gru.app.core.retrieval.GroundedAnswerer
import com.gru.app.core.retrieval.RoutedRetriever
import com.gru.app.core.teaching.ActionContext
import com.gru.app.core.teaching.ActionDispatcher
import com.gru.app.core.teaching.CalculationHandler
import com.gru.app.core.teaching.Calculator
import com.gru.app.core.teaching.Diagnoser
import com.gru.app.core.teaching.GroundedHandler
import com.gru.app.core.teaching.MOST_SUMMARY_PASSAGES
import com.gru.app.core.teaching.MathPlanner
import com.gru.app.core.teaching.MisconceptionHandler
import com.gru.app.core.teaching.MisconceptionRecorder
import com.gru.app.core.teaching.OwnWordsHandler
import com.gru.app.core.teaching.RewriteHandler
import com.gru.app.core.teaching.SafetyClassifier
import com.gru.app.core.teaching.SummaryHandler
import com.gru.app.core.teaching.TeachingSettings
import com.gru.app.core.teaching.TutorHandler
import com.gru.app.core.teaching.instruction
import com.gru.app.feature.diagram.DiagramMaker
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** The actions of the tutor. A later stage registers its own here. */
@Module
@InstallIn(SingletonComponent::class)
object TeachingModule {
    @Provides
    @Singleton
    fun sessionChats() = SessionChats()

    @Provides
    @Singleton
    fun teachingSettings(
        @ApplicationContext context: Context,
    ): TeachingSettings {
        val kept = context.getSharedPreferences("teaching", Context.MODE_PRIVATE)
        return TeachingSettings({ kept.getString(it, null) }) { key, value -> kept.edit { putString(key, value) } }
    }

    @Provides
    @Singleton
    fun memoryStore(
        @ApplicationContext context: Context,
    ): MemoryStore = MemoryStore.open(context)

    @Provides
    fun actionDispatcher(
        answerer: GroundedAnswerer,
        chunks: ChunkContext,
        logger: ContentFreeLogger,
        router: RoutedRetriever,
        @ApplicationContext context: Context,
        generator: StructuredGenerator,
        learning: Learning,
        memories: MemoryStore,
        writer: WritingModel,
        diagrams: DiagramMaker,
    ): ActionDispatcher {
        val search: suspend (ActionContext, String) -> List<SearchHit> = { action, words ->
            router.retrieve(words, action.scope).hits
        }
        val memory = LearningMemory(memories)
        // Only the kind is logged, never the words.
        val recorder =
            MisconceptionRecorder { documentId, finding, calculated ->
                logger.event("misconception", id = finding.type.name.lowercase())
                if (calculated) memory.mistake(documentId, finding)
            }
        val calculator = Calculator(MathPlanner(generator))
        val calculating = CalculationHandler(GroundedHandler(answerer), calculator)
        val direct = MisconceptionHandler(calculating, Diagnoser(generator), recorder, search)
        // Content-free: that it happened, nothing of what was asked.
        val disagreed = { logger.event("tool_disagreement", id = "solution") }
        val outcomes = OutcomeStore.open(context)
        return ActionDispatcher(SafetyClassifier(generator), observe = outcomes::add, memory = memory, learned = {
            fromRecord(learning, outcomes, it)
        }, trace = { trace ->
            val id = "${trace.action.name.lowercase()}.${trace.outcome}"
            logger.event("action", id = id, numbers = mapOf("ms" to trace.millis))
        })
            .register(
                TutorHandler(
                    direct,
                    answerer,
                    AttemptStore.open(context),
                    search,
                    recorder = recorder,
                    calculator = calculator,
                    disagreed = disagreed,
                ),
                StudyAction.ASK,
            ).register(
                GroundedHandler(answerer),
                StudyAction.EXPLAIN,
            ).register(
                RewriteHandler(answerer) { context, words, style ->
                    val instruction = StudyAction.EXPAND.instruction.orEmpty()
                    answerer.answer(instruction, context.scope, words, words, style)
                },
                StudyAction.EXPAND,
                StudyAction.SHORTEN,
            ).register(
                OwnWordsHandler(
                    SummaryHandler({ chunks.passages(it.scope.filter, MOST_SUMMARY_PASSAGES) }) { question, passages ->
                        answerer.over(question, passages)
                    },
                ) { question, passages -> answerer.over(question, passages) },
                StudyAction.SUMMARIZE,
            ).register(PracticeHandler(generator, writer), StudyAction.PRACTICE_QUESTION, StudyAction.TEST)
            .register(PageDiagramHandler(diagrams), StudyAction.VISUALIZE)
    }
}
