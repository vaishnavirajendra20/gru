package com.gru.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.gru.app.feature.dashboard.DashboardActions
import com.gru.app.feature.dashboard.DashboardScreen
import com.gru.app.feature.library.LibraryScreen
import com.gru.app.feature.notebook.NotePageScreen
import com.gru.app.feature.notebook.NotebooksScreen
import com.gru.app.feature.reader.ReaderScreen
import com.gru.app.feature.settings.ModelsScreen
import com.gru.app.feature.tutor.AskScreen

/** Navigation host. Feature graphs are added here as feature modules appear. */
@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            DashboardScreen(
                DashboardActions(
                    open = { navController.navigate(Routes.reader(it)) },
                    library = { navController.navigate(Routes.LIBRARY) },
                    ask = { navController.navigate(Routes.ASK) },
                    models = { navController.navigate(Routes.MODELS) },
                    notebooks = { navController.navigate(Routes.NOTEBOOKS) },
                ),
            )
        }
        composable(Routes.ASK) {
            AskScreen(onBack = { navController.popBackStack() }, onOpenModels = { navController.navigate(Routes.MODELS) })
        }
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
            )
        }
        composable(Routes.NOTEBOOKS) {
            NotebooksScreen(
                onBack = { navController.popBackStack() },
                onOpen = { id, page -> navController.navigate(Routes.notebook(id, page)) },
            )
        }
        composable(Routes.NOTEBOOK) {
            NotePageScreen(onBack = { navController.popBackStack() }, onOpenFile = { navController.navigate(Routes.reader(it)) })
        }
        composable(Routes.MODELS) { ModelsScreen(onBack = { navController.popBackStack() }) }
    }
}
