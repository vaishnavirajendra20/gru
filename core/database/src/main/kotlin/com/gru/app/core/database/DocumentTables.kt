package com.gru.app.core.database

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update

@Entity(tableName = "document", indices = [Index("sha256", unique = true)])
internal data class DocumentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val sha256: String,
    val sizeBytes: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val state: String,
    val pageCount: Int,
    val textPages: Int,
    val error: String?,
    @ColumnInfo(defaultValue = "PDF") val type: String,
    @ColumnInfo(defaultValue = "1") val version: Int,
    @ColumnInfo(defaultValue = "0") val doubtfulPages: Int,
)

@Entity(
    tableName = "document_page",
    primaryKeys = ["documentId", "version", "number"],
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
)
internal data class DocumentPageEntity(
    val documentId: String,
    val version: Int,
    val number: Int,
    val text: String,
    @ColumnInfo(defaultValue = "EMBEDDED") val source: String,
    val confidence: Float?,
)

@Entity(
    tableName = "page_block",
    primaryKeys = ["documentId", "version", "page", "position"],
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
)
internal data class PageBlockEntity(
    val documentId: String,
    val version: Int,
    val page: Int,
    val position: Int,
    val type: String,
    val text: String,
    val boxLeft: Float,
    val boxTop: Float,
    val boxRight: Float,
    val boxBottom: Float,
    val latex: String? = null,
)

@Entity(
    tableName = "document_version",
    primaryKeys = ["documentId", "number"],
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
)
internal data class DocumentVersionEntity(
    val documentId: String,
    val number: Int,
    val sha256: String,
    val sizeBytes: Long,
    val parserVersion: String,
    val chunkerVersion: String,
    val pageCount: Int,
    val createdAt: Long,
)

@Entity(
    tableName = "index_job",
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
)
internal data class IndexJobEntity(
    @PrimaryKey val documentId: String,
    val version: Int,
    val name: String,
    /** One URI per line. */
    val sources: String,
    val stage: String,
    val type: String,
    val page: Int,
    val total: Int,
    val attempt: Int,
    val sha256: String,
    val sizeBytes: Long,
    val error: String?,
)

@Dao
internal interface DocumentDao {
    @Insert
    suspend fun insert(document: DocumentEntity)

    @Update
    suspend fun update(document: DocumentEntity)

    @Query("SELECT * FROM document ORDER BY createdAt DESC")
    suspend fun documents(): List<DocumentEntity>

    @Query("DELETE FROM document WHERE id = :id")
    suspend fun delete(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(page: DocumentPageEntity)

    /** A null [version] means the current one. */
    @Query(
        "SELECT * FROM document_page WHERE documentId = :documentId AND version = " +
            "COALESCE(:version, (SELECT version FROM document WHERE id = :documentId)) ORDER BY number",
    )
    suspend fun pages(
        documentId: String,
        version: Int?,
    ): List<DocumentPageEntity>

    @Insert
    suspend fun insert(blocks: List<PageBlockEntity>)

    @Query("DELETE FROM page_block WHERE documentId = :documentId AND version = :version AND page = :page")
    suspend fun deletePageBlocks(
        documentId: String,
        version: Int,
        page: Int,
    )

    @Query("DELETE FROM page_block WHERE documentId = :documentId AND (:version IS NULL OR version = :version)")
    suspend fun deleteBlocks(
        documentId: String,
        version: Int?,
    )

    @Query(
        "SELECT * FROM page_block WHERE documentId = :documentId AND page = :page AND " +
            "version = COALESCE(:version, (SELECT version FROM document WHERE id = :documentId)) ORDER BY position",
    )
    suspend fun blocks(
        documentId: String,
        page: Int,
        version: Int?,
    ): List<PageBlockEntity>

    @Query("DELETE FROM document_page WHERE documentId = :documentId AND (:version IS NULL OR version = :version)")
    suspend fun deletePages(
        documentId: String,
        version: Int?,
    )
}

@Dao
internal interface ImportDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(job: IndexJobEntity)

    @Query("SELECT * FROM index_job")
    suspend fun jobs(): List<IndexJobEntity>

    @Query("DELETE FROM index_job WHERE documentId = :documentId")
    suspend fun deleteJob(documentId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun add(version: DocumentVersionEntity)

    @Query("SELECT * FROM document_version WHERE documentId = :documentId ORDER BY number")
    suspend fun versions(documentId: String): List<DocumentVersionEntity>
}
