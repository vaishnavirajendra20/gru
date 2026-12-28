package com.gru.app.navigation

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.gru.app.R
import com.gru.app.ui.common.Space

internal val HEADER = 60.dp
private val TRACK_WIDE = 44.dp
private val TRACK_TALL = 24.dp
private val THUMB = 20.dp
private val TOUCH = 48.dp
private val GAP = 2.dp
private const val SLIDE_MILLIS = 200

/** Where a screen sits: the place in the sidebar it belongs to, and its own name when it is inside that place. */
internal class Crumb(
    val place: Destination,
    val page: Int? = null,
)

/** Null for a file, a notebook page or a diagram, which have bars of their own and need the room. */
internal fun crumbFor(route: String?): Crumb? =
    when (route) {
        Routes.REVISION -> Crumb(Destination.PROGRESS, R.string.crumb_revision)
        Routes.FILES -> Crumb(Destination.PROGRESS, R.string.crumb_files)
        Routes.MODELS -> Crumb(Destination.SETTINGS, R.string.crumb_models)
        Routes.MEMORY -> Crumb(Destination.SETTINGS, R.string.crumb_memory)
        Routes.BACKUP -> Crumb(Destination.SETTINGS, R.string.crumb_backup)
        Routes.CLOUD -> Crumb(Destination.SETTINGS, R.string.crumb_cloud)
        else -> Destination.entries.firstOrNull { it.route == route }?.let { Crumb(it) }
    }

/** The top of a wide window: where this is, and the light and dark switch. */
@Composable
internal fun TopHeader(
    crumb: Crumb,
    dark: Boolean,
    onDark: (Boolean) -> Unit,
    onGo: (Destination) -> Unit,
) {
    Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = HEADER).padding(horizontal = Space.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Crumbs(crumb, onGo, Modifier.weight(1f))
            ThemeSwitch(dark, onDark)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** "Home > Progress > Revision": each step but the last goes back to it. */
@Composable
private fun Crumbs(
    crumb: Crumb,
    onGo: (Destination) -> Unit,
    modifier: Modifier,
) {
    val steps =
        buildList {
            add(Destination.HOME.label to Destination.HOME)
            if (crumb.place != Destination.HOME) add(crumb.place.label to crumb.place)
        }
    FlowRow(modifier, itemVerticalAlignment = Alignment.CenterVertically) {
        steps.forEachIndexed { at, (label, place) ->
            if (at > 0) Chevron()
            if (at == steps.lastIndex && crumb.page == null) {
                Here(label)
            } else {
                TextButton(onClick = { onGo(place) }) {
                    Text(stringResource(label), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        crumb.page?.let {
            Chevron()
            Here(it)
        }
    }
}

@Composable
private fun Here(label: Int) {
    Text(stringResource(label), Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.labelLarge)
}

@Composable
private fun Chevron() {
    Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A sliding switch with a sun and a moon. It chooses light or dark outright; Settings can follow the device again. */
@Composable
private fun ThemeSwitch(
    dark: Boolean,
    onDark: (Boolean) -> Unit,
) {
    val at by animateDpAsState(if (dark) TRACK_WIDE - THUMB - GAP else GAP, tween(SLIDE_MILLIS), label = "theme")
    val name = stringResource(R.string.theme_switch)
    Box(
        Modifier
            .size(TOUCH)
            .toggleable(dark, role = Role.Switch, onValueChange = onDark)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.width(TRACK_WIDE).height(TRACK_TALL).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier.offset { IntOffset(at.roundToPx(), 0) }.size(THUMB).background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(if (dark) R.drawable.ic_moon else R.drawable.ic_sun),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}
