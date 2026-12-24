package com.gru.app.di

import android.content.Context
import androidx.core.content.edit
import com.gru.app.core.common.ContentFreeLogger
import com.gru.app.core.database.ChunkContext
import com.gru.app.core.model.StudyAction
import com.gru.app.core.retrieval.GroundedAnswerer
import com.gru.app.core.teaching.ActionDispatcher
import com.gru.app.core.teaching.GroundedHandler
import com.gru.app.core.teaching.MOST_SUMMARY_PASSAGES
import com.gru.app.core.teaching.SummaryHandler
import com.gru.app.core.teaching.TeachingSettings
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
    fun teachingSettings(
        @ApplicationContext context: Context,
    ): TeachingSettings {
        val kept = context.getSharedPreferences("teaching", Context.MODE_PRIVATE)
        return TeachingSettings(kept.getString(MODE, null)) { kept.edit { putString(MODE, it) } }
    }

    private const val MODE = "mode"

    @Provides
    fun actionDispatcher(
        answerer: GroundedAnswerer,
        chunks: ChunkContext,
        logger: ContentFreeLogger,
    ): ActionDispatcher =
        ActionDispatcher({ trace ->
            val id = "${trace.action.name.lowercase()}.${trace.outcome}"
            logger.event("action", id = id, numbers = mapOf("ms" to trace.millis))
        })
            .register(
                GroundedHandler(answerer),
                StudyAction.ASK,
                StudyAction.EXPLAIN,
                StudyAction.EXPAND,
                StudyAction.SHORTEN,
            ).register(
                SummaryHandler({ chunks.passages(it.scope.filter, MOST_SUMMARY_PASSAGES) }) { question, passages ->
                    answerer.over(question, passages)
                },
                StudyAction.SUMMARIZE,
            )
}
