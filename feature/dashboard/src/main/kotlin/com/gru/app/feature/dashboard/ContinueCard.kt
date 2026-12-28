package com.gru.app.feature.dashboard

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gru.app.core.model.Document
import com.gru.app.ui.common.GruButton
import com.gru.app.ui.common.GruCard
import com.gru.app.ui.common.Space

private val COVER_WIDE = 88.dp
private val COVER_TALL = 124.dp
private val EMPTY_ICON = 32.dp

/** The file to go on with, its first page beside it, and how far through it the student is. */
@Composable
internal fun ContinueCard(
    reading: Reading?,
    file: Document?,
    cover: suspend (Document) -> Bitmap?,
    actions: DashboardActions,
) {
    GruCard(Modifier.fillMaxWidth().testTag("section${R.string.dashboard_continue}")) {
        if (reading == null) {
            NothingOpen()
        } else {
            Row(Modifier.padding(Space.medium), horizontalArrangement = Arrangement.spacedBy(Space.medium)) {
                Cover(file, cover)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.small)) {
                    Text(
                        stringResource(R.string.dashboard_continue),
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(reading.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    reading.folder?.let { Quiet(it) }
                    if (reading.pageCount > 0) {
                        LinearProgressIndicator({ reading.page.toFloat() / reading.pageCount }, Modifier.fillMaxWidth())
                    }
                    Quiet(stringResource(R.string.dashboard_page, reading.page, reading.pageCount))
                    GruButton(onClick = { actions.open(reading.id) }) { Text(stringResource(R.string.dashboard_resume)) }
                }
            }
        }
    }
}

@Composable
private fun NothingOpen() {
    Row(
        Modifier.padding(Space.medium),
        horizontalArrangement = Arrangement.spacedBy(Space.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.home_files),
            contentDescription = null,
            modifier = Modifier.size(EMPTY_ICON),
            tint = MaterialTheme.colorScheme.primary,
        )
        Column(verticalArrangement = Arrangement.spacedBy(Space.small)) {
            Text(
                stringResource(R.string.dashboard_continue),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            Quiet(stringResource(R.string.dashboard_nothing_open))
        }
    }
}

/** The first page of the file; a plain book mark until it is drawn, or when it cannot be. */
@Composable
private fun Cover(
    file: Document?,
    cover: suspend (Document) -> Bitmap?,
) {
    val picture by produceState<Bitmap?>(null, file?.id, file?.version) { value = file?.let { cover(it) } }
    Surface(
        Modifier.size(COVER_WIDE, COVER_TALL),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        // A page is white, as the card is: the edge keeps the two apart.
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        val shown = picture
        if (shown == null) {
            Box(contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.home_files), contentDescription = null)
            }
        } else {
            Image(shown.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

/** A line that says less than what is above it. */
@Composable
internal fun Quiet(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
