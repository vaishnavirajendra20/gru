package com.gru.app.feature.notebook

import android.content.res.Resources
import com.gru.app.core.model.SourceLink

/** Which file and page a block came from, or that the file has been removed. */
internal fun Resources.sourceLabel(
    link: SourceLink,
    titles: Map<String, String>,
): String {
    val title = titles[link.documentId] ?: return getString(R.string.note_source_removed, link.page)
    return getString(R.string.note_open_source, title, link.page)
}
