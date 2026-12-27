package com.gru.app.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gru.app.core.model.DocumentType
import com.gru.app.core.model.LibraryQuery
import com.gru.app.core.model.LibrarySort

/** Sort order and filters. A filter only appears once there is something to choose between. */
@Composable
internal fun Filters(
    state: BrowseState,
    onChange: (LibraryQuery) -> Unit,
) {
    val filters = state.browse.filters
    val subjects =
        state.filings.values
            .map { it.subject }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    val tags =
        state.filings.values
            .flatMap { it.tags }
            .distinct()
            .sorted()
    val any = stringResource(R.string.library_any)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Choice(stringResource(R.string.library_sort), filters.sort, LibrarySort.entries, { stringResource(sortName(it)) }) {
            onChange(filters.copy(sort = it))
        }
        val types = DocumentType.entries.associateWith { stringResource(typeName(it)) }
        Choice(stringResource(R.string.library_type), filters.type, listOf(null) + DocumentType.entries, { types[it] ?: any }) {
            onChange(filters.copy(type = it))
        }
        if (subjects.isNotEmpty() || filters.subject != null) {
            Choice(stringResource(R.string.library_subject), filters.subject, listOf(null) + subjects, { it ?: any }) {
                onChange(filters.copy(subject = it))
            }
        }
        if (tags.isNotEmpty() || filters.tag != null) {
            Choice(stringResource(R.string.library_tag), filters.tag, listOf(null) + tags, { it ?: any }) {
                onChange(filters.copy(tag = it))
            }
        }
        FilterChip(
            filters.archived,
            { onChange(filters.copy(archived = !filters.archived)) },
            { Text(stringResource(R.string.library_archived)) },
        )
    }
}

private fun sortName(sort: LibrarySort) =
    when (sort) {
        LibrarySort.NEWEST -> R.string.library_sort_newest
        LibrarySort.NAME -> R.string.library_sort_name
        LibrarySort.LONGEST -> R.string.library_sort_longest
    }

private fun typeName(type: DocumentType) =
    when (type) {
        DocumentType.PDF -> R.string.library_type_pdf
        DocumentType.IMAGE -> R.string.library_type_picture
        DocumentType.TEXT -> R.string.library_type_text
        DocumentType.MARKDOWN -> R.string.library_type_markdown
        DocumentType.DOCX -> R.string.library_type_word
        DocumentType.SLIDES -> R.string.library_type_slides
    }
