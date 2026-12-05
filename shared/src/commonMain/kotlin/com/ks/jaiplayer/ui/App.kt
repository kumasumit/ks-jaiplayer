package com.ks.jaiplayer.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The whole app, the same on every platform; the platform only supplies [JaiPlayerState]. */
@Composable
fun JaiPlayerApp(app: JaiPlayerState) {
    ProvideLanguage(app.language) {
        // The player is always dark, like any video screen (its controls are white on the picture);
        // the other screens follow the theme choice, and System default follows the OS live.
        val inPlayer = app.screen == Screen.Player
        val dark = inPlayer || app.host.theme.isDark(isSystemInDarkTheme())
        JaiTheme(app.host.formFactor, dark, app.host.systemColors(dark).takeIf { !inPlayer }) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                when (app.screen) {
                    Screen.Home -> HomeScreen(app)
                    Screen.Player -> Player(app)
                }
                val library = app.host.library
                val mode = app.browse
                if (library != null && mode != null && app.screen == Screen.Home) {
                    MediaBrowser(library, mode, onFile = { app.browsed(listOf(it)) }, onFolder = app::browsed, onClose = { app.browse = null })
                }
                if (app.showSettings) SettingsDialog(app)
            }
        }
    }
}
