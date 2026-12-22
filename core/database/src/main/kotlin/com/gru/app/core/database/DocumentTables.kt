package com.gru.app.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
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
)

@Entity(
    tableName = "document_page",
    primaryKeys = ["documentId", "number"],
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
)
internal data class DocumentPageEntity(
    val documentId: String,
    val number: Int,
    val text: String,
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

    @Insert
    suspend fun insert(page: DocumentPageEntity)

    @Query("SELECT * FROM document_page WHERE documentId = :documentId ORDER BY number")
    suspend fun pages(documentId: String): List<DocumentPageEntity>

    @Query("DELETE FROM document_page WHERE documentId = :documentId")
    suspend fun deletePages(documentId: String)
}
