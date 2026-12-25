package com.gru.app.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.gru.app.core.model.MemoryCandidate
import com.gru.app.core.model.MemoryCategory
import com.gru.app.core.model.MemoryRecord
import com.gru.app.core.model.Provenance

@Entity(
    tableName = "memory_record",
    indices = [Index("documentId")],
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
)
internal data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val key: String,
    val value: String,
    val provenance: String,
    val confidence: Float,
    val source: String,
    val documentId: String?,
    val createdAt: Long,
    val confirmedAt: Long,
    val times: Int,
    val supersededBy: Long?,
)

@Dao
internal interface MemoryDao {
    @Query("SELECT * FROM memory_record WHERE supersededBy IS NULL ORDER BY confirmedAt DESC, id DESC")
    suspend fun current(): List<MemoryEntity>

    @Insert
    suspend fun insert(record: MemoryEntity): Long

    @Update
    suspend fun update(record: MemoryEntity)

    @Query("UPDATE memory_record SET supersededBy = :by WHERE id = :id")
    suspend fun supersede(
        id: Long,
        by: Long,
    )

    @Transaction
    suspend fun replace(
        old: Long,
        record: MemoryEntity,
    ) = supersede(old, insert(record))

    /** With what it replaced, so that nothing the student removed stays behind. */
    @Query(
        "DELETE FROM memory_record WHERE category = :category AND `key` = :key AND " +
            "(documentId = :documentId OR (documentId IS NULL AND :documentId IS NULL))",
    )
    suspend fun forget(
        category: String,
        key: String,
        documentId: String?,
    )

    @Query("DELETE FROM memory_record")
    suspend fun forgetAll()
}

/** What is remembered about the student. The database is the only copy. */
interface MemoryStore {
    /** What has not been replaced, newest first. */
    suspend fun current(): List<MemoryRecord>

    suspend fun add(record: MemoryRecord)

    /** Changes [record] in place. */
    suspend fun update(record: MemoryRecord)

    /** Keeps [old] as history and makes [record] the current one. */
    suspend fun replace(
        old: MemoryRecord,
        record: MemoryRecord,
    )

    suspend fun forget(record: MemoryRecord)

    suspend fun forgetAll()

    companion object {
        fun open(context: Context): MemoryStore = RoomMemoryStore(GruDatabase.shared(context).memories())
    }
}

internal class RoomMemoryStore(
    private val dao: MemoryDao,
) : MemoryStore {
    override suspend fun current() = dao.current().map(MemoryEntity::toModel)

    override suspend fun add(record: MemoryRecord) {
        dao.insert(record.toEntity())
    }

    override suspend fun update(record: MemoryRecord) = dao.update(record.toEntity())

    override suspend fun replace(
        old: MemoryRecord,
        record: MemoryRecord,
    ) = dao.replace(old.id, record.toEntity())

    override suspend fun forget(record: MemoryRecord) = dao.forget(record.about.category.name, record.about.key, record.about.documentId)

    override suspend fun forgetAll() = dao.forgetAll()
}

private fun MemoryRecord.toEntity() =
    with(about) {
        MemoryEntity(
            id,
            category.name,
            key,
            value,
            provenance.name,
            confidence,
            source,
            documentId,
            createdAt,
            confirmedAt,
            times,
            supersededBy,
        )
    }

private fun MemoryEntity.toModel() =
    MemoryRecord(
        id,
        MemoryCandidate(
            MemoryCategory.valueOf(category),
            key,
            value,
            Provenance.valueOf(provenance),
            confidence,
            source,
            documentId,
        ),
        createdAt,
        confirmedAt,
        times,
        supersededBy,
    )
