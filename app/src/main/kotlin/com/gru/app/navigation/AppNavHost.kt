package com.gru.app.navigation

import android.content.Context
import android.content.Intent
import android.os.Process
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.gru.app.R
import com.gru.app.feature.dashboard.DashboardActions
import com.gru.app.feature.dashboard.DashboardScreen
import com.gru.app.feature.diagram.DiagramScreen
import com.gru.app.feature.diagram.DiagramsScreen
import com.gru.app.feature.library.LibraryScreen
import com.gru.app.feature.notebook.NotePageScreen
import com.gru.app.feature.notebook.NotePageViewModel
import com.gru.app.feature.notebook.NotebooksScreen
import com.gru.app.feature.progress.FilesScreen
import com.gru.app.feature.progress.ProgressScreen
import com.gru.app.feature.progress.RevisionScreen
import com.gru.app.feature.reader.ReaderScreen
import com.gru.app.feature.settings.BackupScreen
import com.gru.app.feature.settings.CloudScreen
import com.gru.app.feature.settings.DisplayPrefs
import com.gru.app.feature.settings.DisplayScreen
import com.gru.app.feature.settings.MemoryScreen
import com.gru.app.feature.settings.ModelsScreen
import com.gru.app.feature.settings.Theme
import com.gru.app.feature.testbook.TestbookScreen
import com.gru.app.feature.tutor.AskScreen
import kotlinx.coroutines.flow.Flow

/** As much of a sentence as the reader is asked to find. */
private const val QUOTE_FOUND = 60

/** From this width the sidebar starts open. */
private val ROOMY = 840.dp

private const val HALF = 0.5f

/** Navigation host. Feature graphs are added here as feature modules appear. */
@Composable
fun AppNavHost(
    prefs: DisplayPrefs,
    onPrefs: (DisplayPrefs) -> Unit,
    shortcuts: Flow<Destination>,
) {
    val navController = rememberNavController()
    val route =
        navController
            .currentBackStackEntryAsState()
            .value
            ?.destination
            ?.route
    val go = { to: Destination ->
        // Home is under everything else: going there is going back, not restoring what was opened from it.
        if (to.route != Routes.HOME || !navController.popBackStack(Routes.HOME, inclusive = false)) {
            navController.navigate(to.route) {
                popUpTo(Routes.HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    val latest by rememberUpdatedState(go)
    LaunchedEffect(shortcuts) { shortcuts.collect { latest(it) } }
    Frame(route, prefs, onPrefs, go) { modifier -> Screens(navController, prefs, onPrefs, modifier) }
}

/**
 * A sidebar and a header round the screens on a wide window; on a narrow one a bar under the top-level screens
 * (UX spec 2).
 */
@Composable
private fun Frame(
    route: String?,
    prefs: DisplayPrefs,
    onPrefs: (DisplayPrefs) -> Unit,
    onGo: (Destination) -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints {
            if (maxWidth >= WIDE) {
                Wide(route, maxWidth >= ROOMY, prefs, onPrefs, onGo, content)
            } else {
                Narrow(route, onGo, content)
            }
        }
    }
}

@Composable
private fun Wide(
    route: String?,
    roomy: Boolean,
    prefs: DisplayPrefs,
    onPrefs: (DisplayPrefs) -> Unit,
    onGo: (Destination) -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    val crumb = crumbFor(route)
    // A file, a page or a diagram wants the width, so names are put away there unless asked for while on it.
    var openHere by rememberSaveable(route) { mutableStateOf(false) }
    val open = if (crumb == null) openHere else prefs.sidebarOpen ?: roomy
    val dark = MaterialTheme.colorScheme.background.luminance() < HALF
    // The status bar stays on the page's own colour, so that its icons can be read above the dark sidebar.
    Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Sidebar(
            route = crumb?.place?.route,
            open = open,
            highContrast = prefs.highContrast,
            onOpen = { if (crumb == null) openHere = it else onPrefs(prefs.copy(sidebarOpen = it)) },
            onGo = onGo,
        )
        val beside = WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Bottom)
        Column(Modifier.weight(1f).fillMaxHeight().consumeWindowInsets(beside.only(WindowInsetsSides.Start))) {
            crumb?.let {
                TopHeader(it, dark, { on -> onPrefs(prefs.copy(theme = if (on) Theme.DARK else Theme.LIGHT)) }, onGo)
            }
            HotNotice()
            content(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Narrow(
    route: String?,
    onGo: (Destination) -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val bar = !typing && Destination.entries.any { it.inBar && it.route == route }
    Column(Modifier.fillMaxSize()) {
        // What the bar already keeps clear of the system's edges is not kept clear twice.
        val taken = if (bar) NavigationBarDefaults.windowInsets.only(WindowInsetsSides.Bottom) else WindowInsets(0)
        HotNotice()
        content(Modifier.weight(1f).consumeWindowInsets(taken))
        if (bar) AppBottomBar(route, onGo)
    }
}

@Composable
private fun Screens(
    navController: NavHostController,
    prefs: DisplayPrefs,
    onPrefs: (DisplayPrefs) -> Unit,
    modifier: Modifier,
) {
    val hinge = hinge()
    NavHost(navController = navController, startDestination = Routes.HOME, modifier = modifier) {
        composable(Routes.HOME) {
            DashboardScreen(
                DashboardActions(
                    open = { navController.navigate(Routes.reader(it)) },
                    library = { navController.navigate(Routes.LIBRARY) },
                    ask = { navController.navigate(Routes.ASK) },
                    models = { navController.navigate(Routes.MODELS) },
                    notebooks = { navController.navigate(Routes.NOTEBOOKS) },
                    progress = { navController.navigate(Routes.PROGRESS) },
                    openSource = { id, quote -> navController.navigate(Routes.reader(id, quote.take(QUOTE_FOUND))) },
                    notebook = { navController.navigate(Routes.notebook(it, null)) },
                ),
                calm = prefs.calm,
            )
        }
        composable(Routes.ASK) {
            AskScreen(onBack = { navController.popBackStack() }, onOpenModels = { navController.navigate(Routes.MODELS) })
        }
        composable(Routes.TESTBOOK) { TestbookScreen(onBack = { navController.popBackStack() }) }
        diagrams(navController)
        composable(Routes.LIBRARY) {
            LibraryScreen(
                onBack = { navController.popBackStack() },
                onOpen = { navController.navigate(Routes.reader(it)) },
                onFind = { id, words -> navController.navigate(Routes.reader(id, words)) },
            )
        }
        composable(Routes.READER) {
            ReaderScreen(
                onBack = { navController.popBackStack() },
                onOpenModels = { navController.navigate(Routes.MODELS) },
                onOpen = { navController.navigate(Routes.reader(it)) },
                notes = { modifier -> NotesPane({ navController.navigate(Routes.reader(it)) }, modifier) },
                hinge = hinge,
                calm = prefs.calm,
            )
        }
        notes(navController)
        composable(Routes.SETTINGS) {
            DisplayScreen(
                prefs,
                onPrefs,
                { navController.navigate(Routes.MODELS) },
                { navController.popBackStack() },
                { navController.navigate(Routes.MEMORY) },
                { navController.navigate(Routes.BACKUP) },
                { navController.navigate(Routes.CLOUD) },
            )
        }
        study(navController)
        composable(Routes.MODELS) { ModelsScreen(onBack = { navController.popBackStack() }) }
    }
}

/** A notebook page, with the tutor beside it when asked for (plan T4.8.1); its answers can be put on the page. */
@Composable
private fun NotebookWithTutor(navController: NavHostController) {
    val notes: NotePageViewModel = hiltViewModel()
    hiltViewModel<OpenedNotebookViewModel>()
    var asking by rememberSaveable { mutableStateOf(false) }
    val tutor = @Composable {
        AskScreen(
            onBack = { asking = false },
            onOpenModels = { navController.navigate(Routes.MODELS) },
            onKeep = notes::keepAnswer,
        )
    }
    SplitPane(side = tutor.takeIf { asking }) {
        NotePageScreen(
            onBack = { navController.popBackStack() },
            onOpenFile = { navController.navigate(Routes.reader(it)) },
            viewModel = notes,
        ) {
            TextButton(onClick = { asking = !asking }) { Text(stringResource(R.string.ask_beside_notes)) }
        }
    }
}

/** Where a folding screen's fold divides the window from top to bottom, in pixels; null on other screens. */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun hinge(): Int? =
    currentWindowAdaptiveInfoV2()
        .windowPosture.hingeList
        .firstOrNull { it.isVertical && it.isSeparating }
        ?.bounds
        ?.center
        ?.x
        ?.toInt()

private fun NavGraphBuilder.diagrams(navController: NavHostController) {
    composable(Routes.DIAGRAMS) {
        DiagramsScreen(
            onBack = { navController.popBackStack() },
            onOpen = { id, leftOut -> navController.navigate(Routes.diagram(id, leftOut)) },
        )
    }
    composable(Routes.DIAGRAM) { entry ->
        DiagramScreen(
            onBack = { navController.popBackStack() },
            onOpenSource = { navController.navigate(Routes.reader(it.documentId, it.quote.take(QUOTE_FOUND))) },
            leftOut = entry.arguments?.getString(LEFT_OUT)?.toIntOrNull() ?: 0,
        )
    }
}

private fun NavGraphBuilder.notes(navController: NavHostController) {
    composable(Routes.NOTEBOOKS) {
        NotebooksScreen(
            onBack = { navController.popBackStack() },
            onOpen = { id, page -> navController.navigate(Routes.notebook(id, page)) },
        )
    }
    composable(Routes.NOTEBOOK) { NotebookWithTutor(navController) }
}

private fun NavGraphBuilder.study(navController: NavHostController) {
    composable(Routes.MEMORY) { MemoryScreen(onBack = { navController.popBackStack() }) }
    composable(Routes.CLOUD) { CloudScreen(onBack = { navController.popBackStack() }) }
    composable(Routes.PROGRESS) {
        ProgressScreen(
            onBack = { navController.popBackStack() },
            onRevise = { navController.navigate(Routes.REVISION) },
            onFiles = { navController.navigate(Routes.FILES) },
        )
    }
    composable(Routes.FILES) { FilesScreen(onBack = { navController.popBackStack() }) }
    composable(Routes.REVISION) { RevisionScreen(onBack = { navController.popBackStack() }) }
    composable(Routes.BACKUP) {
        val context = LocalContext.current
        BackupScreen(onBack = { navController.popBackStack() }, onRestart = { restart(context) })
    }
}

/** Closes the app and opens it again in a new process, so that a prepared restore is put in place first. */
private fun restart(context: Context) {
    val open = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    context.startActivity(Intent.makeRestartActivityTask(open.component))
    Process.killProcess(Process.myPid())
}
