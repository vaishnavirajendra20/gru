package com.gru.app.feature.library

import android.graphics.Bitmap
import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gru.app.core.model.Document
import com.gru.app.ui.common.GruCard
import com.gru.app.ui.common.Space

private val BOOK_WIDTH = 144.dp
private const val PAGE_SHAPE = 0.707f

/** What was being read, newest first, to be scrolled sideways. */
@Composable
internal fun RecentShelf(
    recent: List<RecentRead>,
    cover: suspend (Document) -> Bitmap?,
    onOpen: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.small)) {
        Text(
            stringResource(R.string.library_recent),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.medium)) {
            items(recent, key = { it.document.id }) { Book(it, cover) { onOpen(it.document.id) } }
        }
    }
}

@Composable
private fun Book(
    read: RecentRead,
    cover: suspend (Document) -> Bitmap?,
    onOpen: () -> Unit,
) {
    val pages = read.document.pageCount
    GruCard(onClick = onOpen, modifier = Modifier.width(BOOK_WIDTH)) {
        Cover(read.document, cover, Modifier.fillMaxWidth())
        Column(Modifier.padding(Space.small), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Always two lines, so that the books stand level.
            Text(
                read.document.title,
                style = MaterialTheme.typography.titleSmall,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (pages > 0) LinearProgressIndicator({ read.page.toFloat() / pages }, Modifier.fillMaxWidth())
            Text(stringResource(R.string.library_at_page, read.page, pages), style = MaterialTheme.typography.bodySmall)
            Text(
                DateUtils
                    .getRelativeTimeSpanString(read.openedAt, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS)
                    .toString(),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** The first page of a document, or its title on a plain cover while there is no picture. */
@Composable
internal fun Cover(
    document: Document,
    cover: suspend (Document) -> Bitmap?,
    modifier: Modifier = Modifier,
) {
    val picture by produceState<Bitmap?>(null, document.id, document.version, document.state) {
        value = cover(document)
    }
    Surface(modifier.aspectRatio(PAGE_SHAPE), color = MaterialTheme.colorScheme.secondaryContainer) {
        picture?.let {
            Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } ?: Box(Modifier.padding(Space.small), contentAlignment = Alignment.Center) {
            Text(
                document.title.take(1).uppercase(),
                style = MaterialTheme.typography.headlineMedium,
            )
        }
    }
}
