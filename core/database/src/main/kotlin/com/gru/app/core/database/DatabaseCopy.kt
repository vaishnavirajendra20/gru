package com.gru.app.core.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_CREATE
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READWRITE
import androidx.sqlite.execSQL
import java.io.File

/** The database as one file, for backup (Part 10.1). */
object DatabaseCopy {
    /** Where the database sits inside the app's files. */
    const val PATH = "database/gru.db"
    const val SCHEMA = 21
    private const val BUSY_MILLIS = 15_000

    /** A whole, consistent copy of [database] in the new file [into], safe while the app is writing. */
    fun snapshot(
        database: File,
        into: File,
    ) {
        into.parentFile?.mkdirs()
        into.delete()
        open(database) {
            // The app may be in the middle of writing: wait for it instead of failing at once.
            it.execSQL("PRAGMA busy_timeout = $BUSY_MILLIS")
            it.execSQL("VACUUM INTO '${into.absolutePath.replace("'", "''")}'")
        }
    }

    /** True when [database] is sound, keeps its own rules and is not from a newer version of the app. */
    fun sound(database: File): Boolean =
        database.isFile &&
            runCatching {
                open(database) { connection ->
                    val version = firstValue(connection, "PRAGMA user_version")?.toIntOrNull() ?: 0
                    version in 1..SCHEMA &&
                        firstValue(connection, "PRAGMA integrity_check") == "ok" &&
                        firstValue(connection, "PRAGMA foreign_key_check") == null
                }
            }.getOrDefault(false)

    private fun <T> open(
        file: File,
        work: (SQLiteConnection) -> T,
    ): T {
        val connection = BundledSQLiteDriver().open(file.absolutePath, SQLITE_OPEN_READWRITE or SQLITE_OPEN_CREATE)
        return try {
            work(connection)
        } finally {
            connection.close()
        }
    }

    private fun firstValue(
        connection: SQLiteConnection,
        sql: String,
    ): String? {
        val statement = connection.prepare(sql)
        return try {
            if (statement.step()) statement.getText(0) else null
        } finally {
            statement.close()
        }
    }
}
