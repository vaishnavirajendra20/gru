package com.gru.app

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.modelmanager.CloudAccess
import com.gru.app.feature.settings.Theme
import com.gru.app.navigation.AppNavHost
import com.gru.app.navigation.Destination
import com.gru.app.ui.common.LocalStudyClock
import com.gru.app.ui.theme.GruTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var display: DisplayStore

    @Inject lateinit var study: StudyRecorder

    @Inject lateinit var cloud: CloudAccess

    private val shortcuts = Channel<Destination>(Channel.CONFLATED)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs by display.prefs.collectAsStateWithLifecycle()
            val dark =
                when (prefs.theme) {
                    Theme.SYSTEM -> isSystemInDarkTheme()
                    Theme.LIGHT -> false
                    Theme.DARK -> true
                }
            // The status bar's icons follow the app's theme, which need not be the device's.
            LaunchedEffect(dark) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            GruTheme(dark, prefs.highContrast, prefs.widerSpacing, prefs.dyslexiaFont) {
                CompositionLocalProvider(LocalStudyClock provides study.clock) {
                    WithCloudNotice(cloud) {
                        WithMicrophone { AppNavHost(prefs, display::save, shortcuts.receiveAsFlow()) }
                    }
                }
                BreakReminder(prefs.breakMinutes)
            }
        }
    }

    /** Ctrl with a number goes to that place in the rail, when nothing on screen has used the keys. */
    override fun onKeyShortcut(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        val to = Destination.entries.getOrNull(keyCode - KeyEvent.KEYCODE_1)
        if (to != null) shortcuts.trySend(to)
        return to != null || super.onKeyShortcut(keyCode, event)
    }
}
