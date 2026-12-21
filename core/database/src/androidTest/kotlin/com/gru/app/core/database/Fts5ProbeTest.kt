package com.gru.app.core.database

import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Part 1.3 probe: is SQLite FTS5 available? Compares the framework SQLite of this Android version with the bundled
 * SQLite from androidx.sqlite. Results are EMULATOR-ONLY until the device round (Q-011).
 */
@RunWith(AndroidJUnit4::class)
class Fts5ProbeTest {
    @Test
    fun bundledSqliteSupportsFts5() {
        val connection = BundledSQLiteDriver().open(":memory:")
        try {
            connection.execSQL("CREATE VIRTUAL TABLE docs USING fts5(body)")
            connection.execSQL("INSERT INTO docs(body) VALUES ('net force equals mass times acceleration')")
            val statement = connection.prepare("SELECT COUNT(*) FROM docs WHERE docs MATCH 'force'")
            try {
                statement.step()
                assertEquals(1L, statement.getLong(0))
            } finally {
                statement.close()
            }
        } finally {
            connection.close()
        }
    }

    @Test
    fun reportFrameworkSqliteFts5Support() {
        val db = SQLiteDatabase.create(null)
        val supported =
            try {
                db.execSQL("CREATE VIRTUAL TABLE docs USING fts5(body)")
                true
            } catch (_: android.database.sqlite.SQLiteException) {
                false
            } finally {
                db.close()
            }
        // Recorded, not asserted: the product uses the bundled driver either way.
        println("FRAMEWORK_FTS5=$supported SDK=${android.os.Build.VERSION.SDK_INT}")
    }
}
