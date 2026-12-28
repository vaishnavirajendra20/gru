package com.gru.app.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import com.gru.app.core.model.StudyDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "study_day")
internal data class StudyDayEntity(
    @PrimaryKey val day: Long,
    val seconds: Long,
)

/** The daily goal the student chose; no row while the app works it out. */
@Entity(tableName = "study_goal")
internal data class StudyGoalEntity(
    @PrimaryKey val id: Int,
    val minutes: Int,
)

@Dao
internal interface StudyTimeDao {
    @Query("INSERT OR IGNORE INTO study_day (day, seconds) VALUES (:day, 0)")
    suspend fun start(day: Long)

    @Query("UPDATE study_day SET seconds = seconds + :seconds WHERE day = :day")
    suspend fun more(
        day: Long,
        seconds: Long,
    )

    @Transaction
    suspend fun add(
        day: Long,
        seconds: Long,
    ) {
        start(day)
        more(day, seconds)
    }

    @Query("SELECT * FROM study_day ORDER BY day")
    fun days(): Flow<List<StudyDayEntity>>

    @Query("SELECT minutes FROM study_goal WHERE id = 0")
    fun goal(): Flow<Int?>

    @Query("INSERT OR REPLACE INTO study_goal (id, minutes) VALUES (0, :minutes)")
    suspend fun setGoal(minutes: Int)

    @Query("DELETE FROM study_goal")
    suspend fun clearGoal()
}

/** How long was studied each day. It holds no names of files or topics, only times. */
interface StudyTimeStore {
    suspend fun add(
        day: Long,
        seconds: Long,
    )

    /** Every day with study, oldest first. */
    fun days(): Flow<List<StudyDay>>

    /** The chosen daily goal in minutes, or null while it is left to the app. */
    fun goal(): Flow<Int?>

    suspend fun setGoal(minutes: Int?)

    companion object {
        fun open(context: Context): StudyTimeStore = RoomStudyTimeStore(GruDatabase.shared(context).studyTime())
    }
}

internal class RoomStudyTimeStore(
    private val dao: StudyTimeDao,
) : StudyTimeStore {
    override suspend fun add(
        day: Long,
        seconds: Long,
    ) = dao.add(day, seconds)

    override fun days() = dao.days().map { all -> all.map { StudyDay(it.day, it.seconds) } }

    override fun goal() = dao.goal()

    override suspend fun setGoal(minutes: Int?) = if (minutes == null) dao.clearGoal() else dao.setGoal(minutes)
}
