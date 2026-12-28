package com.gru.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers
import java.io.File

/** The one database (rule R2). Every version change needs a migration here and a test from each earlier version. */
@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        SummaryEntity::class,
        DocumentEntity::class,
        DocumentPageEntity::class,
        ChunkEntity::class,
        EmbeddingEntity::class,
        EmbeddingSetEntity::class,
        DocumentVersionEntity::class,
        IndexJobEntity::class,
        PageBlockEntity::class,
        ReadingProgressEntity::class,
        BookmarkEntity::class,
        FolderEntity::class,
        FilingEntity::class,
        TagEntity::class,
        AnnotationEntity::class,
        NotebookEntity::class,
        NotePageEntity::class,
        NoteBlockEntity::class,
        NoteSnapshotEntity::class,
        AttemptEntity::class,
        OutcomeEntity::class,
        MemoryEntity::class,
        TestEntity::class,
        TestQuestionEntity::class,
        TestAttemptEntity::class,
        TestAnswerEntity::class,
        TestEvaluationEntity::class,
        GoalEntity::class,
        ConceptEntity::class,
        ConceptSourceEntity::class,
        ConceptLinkEntity::class,
        EvidenceEntity::class,
        RevisionEntity::class,
        StudyDayEntity::class,
        StudyGoalEntity::class,
    ],
    version = 23,
    exportSchema = true,
)
// One accessor for each DAO is all this class holds.
@Suppress("TooManyFunctions")
internal abstract class GruDatabase : RoomDatabase() {
    abstract fun conversations(): ConversationDao

    abstract fun attempts(): AttemptDao

    abstract fun outcomes(): OutcomeDao

    abstract fun memories(): MemoryDao

    abstract fun documents(): DocumentDao

    abstract fun chunks(): ChunkDao

    abstract fun embeddings(): EmbeddingDao

    abstract fun imports(): ImportDao

    abstract fun indexes(): IndexDao

    abstract fun feed(): LibraryFeedDao

    abstract fun library(): LibraryDao

    abstract fun filing(): FilingDao

    abstract fun annotations(): AnnotationDao

    abstract fun notebooks(): NotebookDao

    abstract fun noteBlocks(): NoteBlockDao

    abstract fun noteSnapshots(): NoteSnapshotDao

    abstract fun tests(): TestDao

    abstract fun testAttempts(): TestAttemptDao

    abstract fun learning(): LearningDao

    abstract fun studyTime(): StudyTimeDao

    companion object {
        /** Inside the app-private `database` folder of `core/storage`. */
        private const val PATH = "database/gru.db"

        private var instance: GruDatabase? = null

        /** The one connection for the process; every store must use it. */
        @Synchronized
        fun shared(context: Context): GruDatabase = instance ?: open(context.applicationContext).also { instance = it }

        fun open(
            context: Context,
            file: File = File(context.filesDir, PATH),
        ): GruDatabase {
            file.parentFile?.mkdirs()
            return Room
                .databaseBuilder(context, GruDatabase::class.java, file.absolutePath)
                .setDriver(BundledSQLiteDriver())
                // Not WAL: there Room syncs lazily, and a power cut could bring deleted conversations back.
                .setJournalMode(JournalMode.TRUNCATE)
                .setQueryCoroutineContext(Dispatchers.IO)
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                    MIGRATION_9_10,
                    MIGRATION_10_11,
                    MIGRATION_11_12,
                    MIGRATION_12_13,
                    MIGRATION_13_14,
                    MIGRATION_14_15,
                    MIGRATION_15_16,
                    MIGRATION_16_17,
                    MIGRATION_17_18,
                    MIGRATION_18_19,
                    MIGRATION_19_20,
                    MIGRATION_20_21,
                    MIGRATION_21_22,
                    MIGRATION_22_23,
                ).addCallback(createChunkIndex)
                .build()
        }
    }
}

/** A new database gets the search index here; an existing one gets it from [MIGRATION_3_4]. */
private val createChunkIndex =
    object : RoomDatabase.Callback() {
        override fun onCreate(connection: SQLiteConnection) = CHUNK_INDEX_SQL.forEach(connection::execSQL)
    }
