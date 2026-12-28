package com.gru.app.navigation

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.gru.app.R

private val SMALLEST = 6.sp

/** The headings the sidebar puts places under. */
enum class Group(
    val label: Int,
) {
    LEARNING(R.string.nav_group_learning),
    PRACTICE(R.string.nav_group_practice),
    SYSTEM(R.string.nav_group_system),
}

/**
 * The places that can be reached from anywhere, in order; Ctrl with a number follows it. Those not [inBar] are left
 * out of the narrow window's bar, which has no room for them, and are reached from Home.
 */
enum class Destination(
    val route: String,
    val label: Int,
    val icon: Int,
    val group: Group,
    val inBar: Boolean = true,
) {
    HOME(Routes.HOME, R.string.nav_home, R.drawable.nav_home, Group.LEARNING),
    LIBRARY(Routes.LIBRARY, R.string.nav_library, R.drawable.nav_library, Group.LEARNING),
    NOTEBOOKS(Routes.NOTEBOOKS, R.string.nav_notebooks, R.drawable.nav_notebooks, Group.LEARNING),
    TUTOR(Routes.ASK, R.string.nav_tutor, R.drawable.nav_tutor, Group.LEARNING),
    TESTBOOK(Routes.TESTBOOK, R.string.nav_testbook, R.drawable.nav_testbook, Group.PRACTICE),
    DIAGRAMS(Routes.DIAGRAMS, R.string.nav_diagrams, R.drawable.nav_diagrams, Group.PRACTICE),
    PROGRESS(Routes.PROGRESS, R.string.nav_progress, R.drawable.nav_progress, Group.PRACTICE, inBar = false),
    SETTINGS(Routes.SETTINGS, R.string.nav_settings, R.drawable.nav_settings, Group.SYSTEM),
}

@Composable
fun AppBottomBar(
    route: String?,
    onGo: (Destination) -> Unit,
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        Destination.entries.filter { it.inBar }.forEach {
            NavigationBarItem(
                selected = route == it.route,
                onClick = { onGo(it) },
                icon = { Icon(painterResource(it.icon), contentDescription = null) },
                label = { OneLine(stringResource(it.label), LocalTextStyle.current) },
            )
        }
    }
}

/** One line that shrinks to fit, so that no name is cut off at large text sizes. */
@Composable
internal fun OneLine(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        modifier,
        style = style,
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = SMALLEST, maxFontSize = style.fontSize),
    )
}
