package com.gru.app.navigation

import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.gru.app.R

/** The places that can be reached from anywhere, in the order of UX spec 3. Those not built yet are left out. */
enum class Destination(
    val route: String,
    val label: Int,
    val icon: Int,
) {
    HOME(Routes.HOME, R.string.nav_home, R.drawable.nav_home),
    LIBRARY(Routes.LIBRARY, R.string.nav_library, R.drawable.nav_library),
    NOTEBOOKS(Routes.NOTEBOOKS, R.string.nav_notebooks, R.drawable.nav_notebooks),
    TUTOR(Routes.ASK, R.string.nav_tutor, R.drawable.nav_tutor),
    SETTINGS(Routes.MODELS, R.string.nav_settings, R.drawable.nav_settings),
}

@Composable
fun AppRail(
    route: String?,
    onGo: (Destination) -> Unit,
) {
    NavigationRail {
        Destination.entries.forEach {
            NavigationRailItem(
                selected = route == it.route,
                onClick = { onGo(it) },
                icon = { Icon(painterResource(it.icon), contentDescription = null) },
                label = { Text(stringResource(it.label)) },
            )
        }
    }
}

@Composable
fun AppBottomBar(
    route: String?,
    onGo: (Destination) -> Unit,
) {
    NavigationBar {
        Destination.entries.forEach {
            NavigationBarItem(
                selected = route == it.route,
                onClick = { onGo(it) },
                icon = { Icon(painterResource(it.icon), contentDescription = null) },
                label = { Text(stringResource(it.label), maxLines = 1) },
            )
        }
    }
}
