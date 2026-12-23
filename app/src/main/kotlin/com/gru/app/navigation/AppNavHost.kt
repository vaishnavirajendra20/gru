package com.gru.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.gru.app.feature.library.LibraryScreen
import com.gru.app.feature.reader.ReaderScreen
import com.gru.app.feature.settings.ModelsScreen
import com.gru.app.feature.tutor.AskScreen
import com.gru.app.ui.hello.HelloScreen

/** Navigation host. Feature graphs are added here as feature modules appear. */
@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.HELLO) {
        composable(Routes.HELLO) {
            HelloScreen(
                onOpenModels = { navController.navigate(Routes.MODELS) },
                onAsk = { navController.navigate(Routes.ASK) },
                onOpenLibrary = { navController.navigate(Routes.LIBRARY) },
            )
        }
        composable(Routes.ASK) {
            AskScreen(onBack = { navController.popBackStack() }, onOpenModels = { navController.navigate(Routes.MODELS) })
        }
        composable(Routes.LIBRARY) {
            LibraryScreen(
                onBack = { navController.popBackStack() },
                onOpen = { navController.navigate(Routes.reader(it)) },
            )
        }
        composable(Routes.READER) {
            ReaderScreen(onBack = { navController.popBackStack() }, onOpenModels = { navController.navigate(Routes.MODELS) })
        }
        composable(Routes.MODELS) { ModelsScreen(onBack = { navController.popBackStack() }) }
    }
}
