package com.gru.app.core.database

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase

/** Skeleton entity that proves Room, KSP and the bundled SQLite driver work together (Part 1.3). Replaced in Part 2.1. */
@Entity(tableName = "probe")
data class ProbeEntity(
    @PrimaryKey val id: Long,
    val label: String,
)

@Dao
interface ProbeDao {
    @Insert
    suspend fun insert(entity: ProbeEntity)

    @Query("SELECT COUNT(*) FROM probe")
    suspend fun count(): Int
}

@Database(entities = [ProbeEntity::class], version = 1, exportSchema = true)
abstract class GruDatabase : RoomDatabase() {
    abstract fun probeDao(): ProbeDao
}
