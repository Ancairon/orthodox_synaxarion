package gr.orthodox.synaxarion.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import gr.orthodox.synaxarion.data.icons.IconStore
import gr.orthodox.synaxarion.data.prefs.AppSettings
import gr.orthodox.synaxarion.data.prefs.SettingsRepository
import gr.orthodox.synaxarion.ui.components.LocalIconStore
import gr.orthodox.synaxarion.ui.theme.SynaxarionTheme
import gr.orthodox.synaxarion.ui.theme.isDark

private const val UI_PREFS = "ui"
private const val KEY_WINDOW_BACKGROUND = "window_background"

/**
 * Theme, edge-to-edge and window setup shared by every activity. The window background is
 * preset from the last theme used, so a newly opened window (and the system's open/back
 * animations) never shows the system theme's color while the app theme is still loading.
 */
fun ComponentActivity.setAppContent(
    settingsRepository: SettingsRepository,
    iconStore: IconStore,
    content: @Composable () -> Unit,
) {
    val uiPrefs = getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)
    uiPrefs.getInt(KEY_WINDOW_BACKGROUND, 0).takeIf { it != 0 }?.let { window.setBackgroundDrawable(ColorDrawable(it)) }
    enableEdgeToEdge()

    setContent {
        val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
        val dark = settings.themeMode.isDark()

        // Status/navigation bar icons follow the app theme, which may differ from the system theme.
        DisposableEffect(dark) {
            val style = if (dark) {
                SystemBarStyle.dark(Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            }
            enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            onDispose {}
        }

        SynaxarionTheme(themeMode = settings.themeMode, dynamicColor = settings.dynamicColor) {
            val background = MaterialTheme.colorScheme.background.toArgb()
            LaunchedEffect(background) {
                window.setBackgroundDrawable(ColorDrawable(background))
                uiPrefs.edit { putInt(KEY_WINDOW_BACKGROUND, background) }
            }
            CompositionLocalProvider(LocalIconStore provides iconStore, content = content)
        }
    }
}
