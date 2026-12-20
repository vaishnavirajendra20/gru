package com.example.localtutor.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.localtutor.ui.hello.HelloScreen

/** Navigation host. Feature graphs are added here as feature modules appear. */
@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.HELLO) {
        composable(Routes.HELLO) { HelloScreen() }
    }
}
