package com.gru.app.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import com.gru.app.core.model.AnnotationType
import com.gru.app.core.model.HighlightColour
import com.gru.app.core.model.PageAnnotation
import com.gru.app.core.model.PageBox
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(
    tableName = "annotation",
    indices = [Index("documentId")],
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.CASCADE)],
)
internal data class AnnotationEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val version: Int,
    val page: Int,
    val type: String,
    val colour: String,
    /** "left,top,right,bottom" for each line, joined by ";". */
    val boxes: String,
    val text: String,
    val before: String,
    val after: String,
    val note: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Dao
internal interface AnnotationDao {
    @Query("SELECT * FROM annotation WHERE documentId = :documentId ORDER BY page, createdAt, id")
    fun follow(documentId: String): Flow<List<AnnotationEntity>>

    @Query("SELECT * FROM annotation WHERE documentId = :documentId ORDER BY page, createdAt, id")
    suspend fun of(documentId: String): List<AnnotationEntity>

    @Upsert
    suspend fun save(annotation: AnnotationEntity)

    @Query("DELETE FROM annotation WHERE id = :id")
    suspend fun delete(id: String)
}

/** The student's highlights and notes. Removing a document removes them. */
interface AnnotationStore {
    /** In page order, as they change. */
    fun annotations(documentId: String): Flow<List<PageAnnotation>>

    suspend fun of(documentId: String): List<PageAnnotation>

    /** Adds the annotation, or puts it in place of the one with the same id. */
    suspend fun save(annotation: PageAnnotation)

    suspend fun delete(id: String)

    companion object {
        fun open(context: Context): AnnotationStore = RoomAnnotationStore(GruDatabase.shared(context).annotations())
    }
}

internal class RoomAnnotationStore(
    private val dao: AnnotationDao,
) : AnnotationStore {
    override fun annotations(documentId: String) = dao.follow(documentId).map { all -> all.map { it.toModel() } }

    override suspend fun of(documentId: String) = dao.of(documentId).map { it.toModel() }

    override suspend fun save(annotation: PageAnnotation) = dao.save(annotation.toEntity())

    override suspend fun delete(id: String) = dao.delete(id)
}

private fun PageAnnotation.toEntity() =
    AnnotationEntity(
        id,
        documentId,
        version,
        page,
        type.name,
        colour.name,
        boxes.joinToString(";") { "${it.left},${it.top},${it.right},${it.bottom}" },
        text,
        before,
        after,
        note,
        createdAt,
        updatedAt,
    )

private fun AnnotationEntity.toModel() =
    PageAnnotation(
        id,
        documentId,
        version,
        page,
        AnnotationType.valueOf(type),
        HighlightColour.valueOf(colour),
        boxes.split(';').filter(String::isNotEmpty).map { box ->
            val (left, top, right, bottom) = box.split(',').map(String::toFloat)
            PageBox(left, top, right, bottom)
        },
        text,
        before,
        after,
        note,
        createdAt,
        updatedAt,
    )
