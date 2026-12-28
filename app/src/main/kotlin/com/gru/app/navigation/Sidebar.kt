package com.gru.app.navigation

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gru.app.R
import com.gru.app.ui.common.Space

private val OPEN = 260.dp
private val CLOSED = 76.dp
private val ITEM = 48.dp
private val ICON = 20.dp
private val INDENT = 12.dp
private const val SLIDE_MILLIS = 200
private const val HALF_TURN = 180f

/** The sidebar is dark whatever the theme. */
private class SidebarColors(
    val back: Color,
    val chosen: Color,
    val onChosen: Color,
    val quiet: Color,
)

private val Night =
    SidebarColors(
        back = Color(0xFF12151C),
        chosen = Color(0xFF1E2A44),
        onChosen = Color(0xFFDBE6FF),
        quiet = Color(0xFF9AA4B2),
    )

private val Stark = SidebarColors(back = Color.Black, chosen = Color(0xFFFFE16B), onChosen = Color.Black, quiet = Color.White)

/** The places down the side of a wide window, under their headings: names and icons when [open], icons when not. */
@Composable
internal fun Sidebar(
    route: String?,
    open: Boolean,
    highContrast: Boolean,
    onOpen: (Boolean) -> Unit,
    onGo: (Destination) -> Unit,
) {
    val colors = if (highContrast) Stark else Night
    val width by animateDpAsState(if (open) OPEN else CLOSED, tween(SLIDE_MILLIS), label = "sidebar")
    Column(
        Modifier
            .fillMaxHeight()
            .background(colors.back)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Bottom))
            .width(width),
    ) {
        Brand(open, colors, onOpen)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Space.small),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Destination.entries.groupBy { it.group }.forEach { (group, places) ->
                if (open) {
                    Text(
                        stringResource(group.label),
                        Modifier.padding(start = INDENT, top = Space.medium, bottom = Space.small).semantics { heading() },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.quiet,
                    )
                }
                places.forEach { Place(it, route == it.route, open, colors) { onGo(it) } }
            }
        }
    }
}

@Composable
private fun Brand(
    open: Boolean,
    colors: SidebarColors,
    onOpen: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = HEADER).padding(horizontal = Space.small),
        horizontalArrangement = if (open) Arrangement.SpaceBetween else Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (open) {
            Text(
                stringResource(R.string.app_name),
                Modifier.padding(start = INDENT),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
            )
        }
        IconButton(onClick = { onOpen(!open) }) {
            Icon(
                painterResource(R.drawable.ic_chevron),
                stringResource(if (open) R.string.sidebar_collapse else R.string.sidebar_expand),
                Modifier.rotate(if (open) 0f else HALF_TURN),
                tint = colors.quiet,
            )
        }
    }
}

@Composable
private fun Place(
    place: Destination,
    chosen: Boolean,
    open: Boolean,
    colors: SidebarColors,
    onGo: () -> Unit,
) {
    val name = stringResource(place.label)
    val ink = if (chosen) colors.onChosen else colors.quiet
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = ITEM)
            .clip(MaterialTheme.shapes.small)
            .background(if (chosen) colors.chosen else Color.Transparent)
            .selectable(chosen, role = Role.Tab, onClick = onGo)
            .padding(horizontal = INDENT),
        horizontalArrangement = if (open) Arrangement.spacedBy(INDENT) else Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(place.icon),
            contentDescription = name.takeUnless { open },
            modifier = Modifier.size(ICON),
            tint = ink,
        )
        if (open) OneLine(name, MaterialTheme.typography.labelLarge.copy(color = ink))
    }
}
