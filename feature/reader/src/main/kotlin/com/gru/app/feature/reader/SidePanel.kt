package com.gru.app.feature.reader

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** True while a notebook page is beside the pages, so that chosen words can be dragged onto it. */
internal val LocalNotesShown = compositionLocalOf { false }

/**
 * The panel beside (or under) the pages: the tutor, a notebook page, or the place kept for diagrams. Each keeps
 * what was in it while another is shown. [notes] is supplied by the app, since this module knows no notebook screens.
 */
@Composable
internal fun SidePanel(
    side: Side,
    onSide: (Side) -> Unit,
    notes: (@Composable (Modifier) -> Unit)?,
    modifier: Modifier,
    tutor: @Composable (Modifier) -> Unit,
) {
    val held = rememberSaveableStateHolder()
    Column(modifier) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Side.entries.filter { notes != null || it != Side.NOTES }.forEach {
                FilterChip(side == it, { onSide(it) }, { Text(stringResource(it.label)) })
            }
        }
        Box(Modifier.weight(1f)) {
            held.SaveableStateProvider(side) {
                when (side) {
                    Side.TUTOR -> tutor(Modifier.fillMaxSize())
                    Side.NOTES -> notes?.invoke(Modifier.fillMaxSize())
                    Side.DIAGRAM -> Text(stringResource(R.string.side_diagram_later), Modifier.padding(16.dp))
                }
            }
        }
    }
}

/**
 * The share of a [width] wide area, starting [left] pixels into the window, that ends at a folding screen's [hinge];
 * null when the hinge would leave either side too narrow (plan T4.8.1).
 */
internal fun hingeShare(
    hinge: Int,
    left: Float,
    width: Float,
    allowed: ClosedFloatingPointRange<Float>,
): Float? = if (width <= 0f) null else ((hinge - left) / width).takeIf { it in allowed }
