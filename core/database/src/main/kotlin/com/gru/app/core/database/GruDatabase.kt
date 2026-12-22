package com.gru.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import java.io.File

/** The one database (rule R2). Every version change needs a migration here and a test from each earlier version. */
@Database(entities = [ConversationEntity::class, MessageEntity::class, SummaryEntity::class], version = 2, exportSchema = true)
internal abstract class GruDatabase : RoomDatabase() {
    abstract fun conversations(): ConversationDao

    companion object {
        /** Inside the app-private `database` folder of `core/storage`. */
        private const val PATH = "database/gru.db"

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
                .addMigrations(MIGRATION_1_2)
                .build()
        }
    }
}
