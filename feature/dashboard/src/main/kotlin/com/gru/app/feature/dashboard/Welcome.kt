package com.gru.app.feature.dashboard

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gru.app.ui.common.GruCard
import com.gru.app.ui.common.Space
import java.util.Calendar

private const val NOON = 12
private const val EVENING = 17
private const val MORNING = 4
private val TILE_LEAST = 150.dp
private val TILE_TALL = 64.dp
private val BADGE = 36.dp
private val ICON = 20.dp
private val GAP = 12.dp

/** Good morning from four, afternoon from noon, evening from five and through the night. */
internal fun greetingFor(hour: Int): Int =
    when (hour) {
        in MORNING until NOON -> R.string.dashboard_morning
        in NOON until EVENING -> R.string.dashboard_afternoon
        else -> R.string.dashboard_evening
    }

/** The greeting and the ways into the rest of the app: two tiles to a row on a phone, four where there is room. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Welcome(actions: DashboardActions) {
    val greeting = remember { greetingFor(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
    Column(Modifier.padding(top = Space.large), verticalArrangement = Arrangement.spacedBy(Space.medium)) {
        Text(
            stringResource(greeting),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineLarge,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GAP),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            // Wider with larger text, so that a long word is not broken in two.
            val tile = Modifier.weight(1f).widthIn(min = TILE_LEAST * LocalDensity.current.fontScale)
            Shortcut(R.string.dashboard_library, R.drawable.home_files, tile, actions.library)
            Shortcut(R.string.dashboard_ask, R.drawable.home_tutor, tile, actions.ask)
            Shortcut(R.string.dashboard_notebooks, R.drawable.home_notes, tile, actions.notebooks)
            Shortcut(R.string.dashboard_progress, R.drawable.home_progress, tile, actions.progress)
        }
    }
}

@Composable
private fun Shortcut(
    @StringRes label: Int,
    @DrawableRes icon: Int,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    GruCard(modifier, onClick = onClick) {
        Row(
            Modifier.heightIn(min = TILE_TALL).padding(GAP),
            horizontalArrangement = Arrangement.spacedBy(GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(BADGE).background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.medium),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier.size(ICON),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
        }
    }
}
