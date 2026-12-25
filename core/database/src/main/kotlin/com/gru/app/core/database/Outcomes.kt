package com.gru.app.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import com.gru.app.core.model.Observation
import com.gru.app.core.model.StrategyOutcome

@Entity(
    tableName = "strategy_outcome",
    indices = [Index("documentId")],
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
)
internal data class OutcomeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val strategy: String,
    val observation: String,
    val documentId: String,
    val createdAt: Long,
)

@Dao
internal interface OutcomeDao {
    @Insert
    suspend fun add(outcome: OutcomeEntity)

    @Query("SELECT * FROM strategy_outcome ORDER BY id")
    suspend fun all(): List<OutcomeEntity>
}

/** What was seen after strategies were used. Removing a document removes what was seen in it. */
interface OutcomeStore {
    suspend fun add(outcome: StrategyOutcome)

    suspend fun all(): List<StrategyOutcome>

    companion object {
        fun open(context: Context): OutcomeStore = RoomOutcomeStore(GruDatabase.shared(context).outcomes())
    }
}

internal class RoomOutcomeStore(
    private val dao: OutcomeDao,
) : OutcomeStore {
    override suspend fun add(outcome: StrategyOutcome) =
        with(outcome) {
            dao.add(OutcomeEntity(strategy = strategy, observation = observation.name, documentId = documentId, createdAt = at))
        }

    override suspend fun all() =
        dao.all().map { StrategyOutcome(it.strategy, Observation.valueOf(it.observation), it.documentId, it.createdAt) }
}
