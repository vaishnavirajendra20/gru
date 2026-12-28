package com.gru.app.feature.notebook

import androidx.compose.ui.graphics.Color
import com.gru.app.core.model.Folder
import com.gru.app.core.model.Notebook

/** One shelf: the notebooks of a folder, or with a null [folderId] those in none. */
internal data class ShelfRow(
    val folderId: String?,
    val notebooks: List<Notebook>,
)

/**
 * The shelves to show. The top one holds what is in no folder, or in one that has since been removed, so that no
 * notebook is ever out of sight.
 */
internal fun shelvesOf(
    notebooks: List<Notebook>,
    folders: List<Folder>,
    chosen: String?,
): List<ShelfRow> {
    if (chosen != null) return listOf(ShelfRow(chosen, notebooks.filter { it.folderId == chosen }))
    val known = folders.map { it.id }.toSet()
    val loose = ShelfRow(null, notebooks.filter { it.folderId !in known })
    return listOf(loose) + folders.map { folder -> ShelfRow(folder.id, notebooks.filter { it.folderId == folder.id }) }
}

/** Deep cloth colours, all dark enough for the cream lettering. */
internal val COVERS =
    listOf(
        Color(0xFF8A3B12),
        Color(0xFF1F5C57),
        Color(0xFF2C4570),
        Color(0xFF6B3358),
        Color(0xFF4F5B22),
        Color(0xFF5A4030),
    )
internal val LETTERING = Color(0xFFFFF4E6)

/** The shelf boards, a mid brown that stands out by day and does not glare at night. */
internal val WOOD = Color(0xFF8A6A48)

/** The same notebook always has the same colour; it is worked out, not stored. */
internal fun coverOf(id: String): Color = COVERS[id.hashCode().mod(COVERS.size)]
