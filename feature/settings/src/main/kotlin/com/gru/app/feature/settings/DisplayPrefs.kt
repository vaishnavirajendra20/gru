package com.gru.app.feature.settings

/** Light or dark, or whatever the device says. */
enum class Theme { SYSTEM, LIGHT, DARK }

/**
 * How the app looks and paces itself (plan T4.9.2). These are choices the student makes, never something the app
 * works out about them (master 1A.4).
 */
data class DisplayPrefs(
    val theme: Theme = Theme.SYSTEM,
    val highContrast: Boolean = false,
    val widerSpacing: Boolean = false,
    /** OpenDyslexic for the app's own text. */
    val dyslexiaFont: Boolean = false,
    /** Fewer things on the home screen and above the page. */
    val calm: Boolean = false,
    /** Minutes of study after which a break is suggested; 0 for never. */
    val breakMinutes: Int = 0,
    /** Whether the sidebar shows names; null to decide by how wide the window is. */
    val sidebarOpen: Boolean? = null,
)
