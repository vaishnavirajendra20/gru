package com.gru.app

import android.content.Context
import androidx.core.content.edit
import com.gru.app.feature.settings.DisplayPrefs
import com.gru.app.feature.settings.Theme
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** The display choices, kept in the app's private preferences. */
@Singleton
class DisplayStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val kept = context.getSharedPreferences("display", Context.MODE_PRIVATE)
        private val now = MutableStateFlow(read())
        val prefs: StateFlow<DisplayPrefs> = now.asStateFlow()

        fun save(prefs: DisplayPrefs) {
            kept.edit {
                putString(THEME, prefs.theme.name)
                putBoolean(CONTRAST, prefs.highContrast)
                putBoolean(SPACING, prefs.widerSpacing)
                putBoolean(FONT, prefs.dyslexiaFont)
                putBoolean(CALM, prefs.calm)
                putInt(BREAK, prefs.breakMinutes)
                prefs.sidebarOpen?.let { putBoolean(SIDEBAR, it) }
            }
            now.value = prefs
        }

        private fun read() =
            DisplayPrefs(
                theme = Theme.entries.firstOrNull { it.name == kept.getString(THEME, null) } ?: Theme.SYSTEM,
                highContrast = kept.getBoolean(CONTRAST, false),
                widerSpacing = kept.getBoolean(SPACING, false),
                dyslexiaFont = kept.getBoolean(FONT, false),
                calm = kept.getBoolean(CALM, false),
                breakMinutes = kept.getInt(BREAK, 0),
                sidebarOpen = if (kept.contains(SIDEBAR)) kept.getBoolean(SIDEBAR, true) else null,
            )

        private companion object {
            const val THEME = "theme"
            const val CONTRAST = "contrast"
            const val SPACING = "spacing"
            const val FONT = "font"
            const val CALM = "calm"
            const val BREAK = "break"
            const val SIDEBAR = "sidebar"
        }
    }
