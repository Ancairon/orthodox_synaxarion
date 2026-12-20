package gr.orthodox.synaxarion.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import gr.orthodox.synaxarion.data.prefs.ThemeMode

fun supportsDynamicColor(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK, ThemeMode.OLED -> true
}

@Composable
fun SynaxarionTheme(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    content: @Composable () -> Unit,
) {
    val dark = themeMode.isDark()
    val context = LocalContext.current
    val base = when {
        dynamicColor && supportsDynamicColor() ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> LiturgicalDarkColors
        else -> LiturgicalLightColors
    }
    val colorScheme = if (themeMode == ThemeMode.OLED) base.toOled() else base

    // OLED keeps the frame as black as the background, so it never stands out. In light mode the
    // cards are close to surfaceContainer, so a dimmer frame keeps the inner screen's edge visible (decision 72).
    val frame = when {
        themeMode == ThemeMode.OLED -> colorScheme.background
        dark -> colorScheme.surfaceContainer
        else -> colorScheme.surfaceDim
    }
    MaterialTheme(colorScheme = colorScheme) {
        CompositionLocalProvider(LocalFrameColor provides frame, content = content)
    }
}

/** Colour of the bars that frame each screen's content (decision 72). */
val LocalFrameColor = staticCompositionLocalOf { Color.Unspecified }
