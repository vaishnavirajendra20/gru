package com.gru.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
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
    ],
    version = 3,
    exportSchema = true,
)
internal abstract class GruDatabase : RoomDatabase() {
    abstract fun conversations(): ConversationDao

    abstract fun documents(): DocumentDao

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
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
        }
    }
}
