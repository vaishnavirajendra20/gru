package com.gru.app.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.NoteBlock
import com.gru.app.core.model.NoteSnapshot
import com.gru.app.core.model.SourceLink
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

/** How many earlier versions of a page are kept. */
private const val KEPT = 10

@Entity(
    tableName = "note_block",
    indices = [Index("pageId"), Index("documentId")],
    foreignKeys = [
        ForeignKey(NotePageEntity::class, ["id"], ["pageId"], onDelete = ForeignKey.CASCADE),
        // Removing a file keeps the student's notes; the link says the source was removed (docs/data/DELETION.md).
        ForeignKey(DocumentEntity::class, ["id"], ["documentId"], onDelete = ForeignKey.SET_NULL),
    ],
)
internal data class NoteBlockEntity(
    @PrimaryKey val id: String,
    val pageId: String,
    val position: Int,
    val kind: String,
    val text: String,
    val image: String?,
    val documentId: String?,
    /** Set when the block has a link, even one whose file is gone. */
    val sourcePage: Int?,
    val annotationId: String?,
)

@Entity(
    tableName = "note_snapshot",
    indices = [Index("pageId")],
    foreignKeys = [ForeignKey(NotePageEntity::class, ["id"], ["pageId"], onDelete = ForeignKey.CASCADE)],
)
internal data class NoteSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val pageId: String,
    val takenAt: Long,
    val content: String,
)

@Dao
internal interface NoteBlockDao {
    @Query("SELECT * FROM note_block WHERE pageId = :pageId ORDER BY position, id")
    fun follow(pageId: String): Flow<List<NoteBlockEntity>>

    @Query("SELECT * FROM note_block WHERE pageId = :pageId ORDER BY position, id")
    suspend fun of(pageId: String): List<NoteBlockEntity>

    @Upsert
    suspend fun save(blocks: List<NoteBlockEntity>)

    @Query("UPDATE note_block SET text = :text WHERE id = :id")
    suspend fun setText(
        id: String,
        text: String,
    )

    @Query("UPDATE note_page SET title = :title WHERE id = :pageId")
    suspend fun setTitle(
        pageId: String,
        title: String,
    )

    @Query("DELETE FROM note_block WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
internal interface NoteSnapshotDao {
    @Query("SELECT * FROM note_snapshot WHERE pageId = :pageId ORDER BY id DESC")
    suspend fun of(pageId: String): List<NoteSnapshotEntity>

    @Upsert
    suspend fun save(snapshot: NoteSnapshotEntity)

    @Query(
        "DELETE FROM note_snapshot WHERE pageId = :pageId AND id NOT IN " +
            "(SELECT id FROM note_snapshot WHERE pageId = :pageId ORDER BY id DESC LIMIT :kept)",
    )
    suspend fun prune(
        pageId: String,
        kept: Int,
    )

    @Query("DELETE FROM note_block WHERE pageId = :pageId")
    suspend fun clear(pageId: String)

    @Query("SELECT id FROM document")
    suspend fun documentIds(): List<String>

    @Upsert
    suspend fun put(blocks: List<NoteBlockEntity>)

    @Transaction
    suspend fun replace(
        pageId: String,
        blocks: List<NoteBlockEntity>,
    ) {
        clear(pageId)
        val held = documentIds().toSet()
        put(blocks.map { if (it.documentId in held) it else it.copy(documentId = null) })
    }
}

/** What is on notebook pages, and how pages were before (plan T4.6.2, T4.6.3). */
interface NoteBlockStore {
    /** In page order, as they change. */
    fun blocks(pageId: String): Flow<List<NoteBlock>>

    suspend fun of(pageId: String): List<NoteBlock>

    /** Adds the blocks, or puts them in place of those with the same ids. */
    suspend fun save(blocks: List<NoteBlock>)

    /** Does nothing if the block is gone. */
    suspend fun setText(
        blockId: String,
        text: String,
    )

    /** A page's title is typed like its text, so it is saved the same way. */
    suspend fun setTitle(
        pageId: String,
        title: String,
    )

    suspend fun delete(blockId: String)

    /** Keeps the page as it is now, unless that is empty or already the newest version kept. */
    suspend fun snapshot(
        pageId: String,
        at: Long,
    )

    /** Newest first. */
    suspend fun snapshots(pageId: String): List<NoteSnapshot>

    /** Puts the page back as it was; what it holds now is kept as a version first. */
    suspend fun restore(
        pageId: String,
        snapshotId: Long,
        at: Long,
    )

    companion object {
        fun open(context: Context): NoteBlockStore =
            GruDatabase.shared(context).let { RoomNoteBlockStore(it.noteBlocks(), it.noteSnapshots()) }
    }
}

internal class RoomNoteBlockStore(
    private val dao: NoteBlockDao,
    private val versions: NoteSnapshotDao,
) : NoteBlockStore {
    override fun blocks(pageId: String) = dao.follow(pageId).map { all -> all.map { it.toModel() } }

    override suspend fun of(pageId: String) = dao.of(pageId).map { it.toModel() }

    override suspend fun save(blocks: List<NoteBlock>) = dao.save(blocks.map { it.toEntity() })

    override suspend fun setText(
        blockId: String,
        text: String,
    ) = dao.setText(blockId, text)

    override suspend fun setTitle(
        pageId: String,
        title: String,
    ) = dao.setTitle(pageId, title)

    override suspend fun delete(blockId: String) = dao.delete(blockId)

    override suspend fun snapshot(
        pageId: String,
        at: Long,
    ) {
        val now = dao.of(pageId)
        if (now.isEmpty()) return
        val content = JSONArray(now.map { it.toJson() }).toString()
        if (versions.of(pageId).firstOrNull()?.content == content) return
        versions.save(NoteSnapshotEntity(0, pageId, at, content))
        versions.prune(pageId, KEPT)
    }

    override suspend fun snapshots(pageId: String) =
        versions.of(pageId).map { NoteSnapshot(it.id, it.takenAt, blocksIn(it.content, pageId).map { block -> block.toModel() }) }

    override suspend fun restore(
        pageId: String,
        snapshotId: Long,
        at: Long,
    ) {
        val wanted = versions.of(pageId).firstOrNull { it.id == snapshotId } ?: return
        snapshot(pageId, at)
        versions.replace(pageId, blocksIn(wanted.content, pageId))
    }
}

private fun NoteBlockEntity.toJson() =
    JSONObject()
        .put("id", id)
        .put("position", position)
        .put("kind", kind)
        .put("text", text)
        .putOpt("image", image)
        .putOpt("documentId", documentId)
        .putOpt("sourcePage", sourcePage)
        .putOpt("annotationId", annotationId)

private fun blocksIn(
    content: String,
    pageId: String,
): List<NoteBlockEntity> {
    val all = JSONArray(content)
    return (0 until all.length()).map { i ->
        val block = all.getJSONObject(i)
        NoteBlockEntity(
            block.getString("id"),
            pageId,
            block.getInt("position"),
            block.getString("kind"),
            block.getString("text"),
            block.optString("image").ifEmpty { null },
            block.optString("documentId").ifEmpty { null },
            if (block.has("sourcePage")) block.getInt("sourcePage") else null,
            block.optString("annotationId").ifEmpty { null },
        )
    }
}

private fun NoteBlock.toEntity() =
    NoteBlockEntity(id, pageId, position, kind.name, text, image, link?.documentId, link?.page, link?.annotationId)

private fun NoteBlockEntity.toModel() =
    NoteBlock(
        id,
        pageId,
        position,
        BlockKind.valueOf(kind),
        text,
        image,
        sourcePage?.let { SourceLink(documentId, it, annotationId) },
    )
