package com.gru.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gru.app.R
import com.gru.app.feature.notebook.NotePageScreen
import com.gru.app.feature.notebook.NotebooksScreen
import com.gru.app.feature.notebook.PAGE_ID

/** From this width two things fit side by side (UX spec 2). */
val WIDE = 600.dp

private const val SHARE = 0.55f
private val SHARES = 0.35f..0.7f
private val HANDLE = 16.dp

/**
 * [main], with [side] beside it on a wide window or under it on a narrow one (plan T4.8.1). [main] stays where it is
 * in the composition when [side] opens or closes, so it keeps its place.
 */
@Composable
fun SplitPane(
    side: (@Composable () -> Unit)?,
    main: @Composable () -> Unit,
) {
    var share by rememberSaveable { mutableFloatStateOf(SHARE) }
    // Movable, so that both keep what is in them when the window turns them from side by side to one over the other.
    val first by rememberUpdatedState(main)
    val second by rememberUpdatedState(side)
    val kept = remember { movableContentOf { first() } }
    val beside = remember { movableContentOf { second?.invoke() } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= WIDE) {
            val total = with(LocalDensity.current) { maxWidth.toPx() }
            val description = stringResource(R.string.pane_divider)
            Row(Modifier.fillMaxSize()) {
                Box((if (side == null) Modifier.fillMaxWidth() else Modifier.fillMaxWidth(share)).fillMaxHeight()) { kept() }
                if (side != null) {
                    Box(
                        Modifier
                            .width(HANDLE)
                            .fillMaxHeight()
                            .safeDrawingPadding()
                            .semantics { contentDescription = description }
                            .draggable(
                                rememberDraggableState { share = (share + it / total).coerceIn(SHARES) },
                                Orientation.Horizontal,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.width(2.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
                    }
                    Box(Modifier.weight(1f).fillMaxHeight()) { beside() }
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) { kept() }
                if (side != null) {
                    HorizontalDivider()
                    Box(Modifier.weight(1f).fillMaxWidth()) { beside() }
                }
            }
        }
    }
}

private const val SHELF = "shelf"

/** The notebooks in a panel of their own, with their own back stack, beside what is being read. */
@Composable
fun NotesPane(
    onOpenFile: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pane = rememberNavController()
    NavHost(navController = pane, startDestination = SHELF, modifier = modifier) {
        composable(SHELF) {
            NotebooksScreen(onBack = null, onOpen = { id, page -> pane.navigate(Routes.notebook(id, page)) })
        }
        composable(
            Routes.NOTEBOOK,
            arguments =
                listOf(
                    navArgument(PAGE_ID) {
                        type = NavType.StringType
                        nullable = true
                    },
                ),
        ) {
            NotePageScreen(onBack = { pane.popBackStack() }, onOpenFile = onOpenFile)
        }
    }
}
