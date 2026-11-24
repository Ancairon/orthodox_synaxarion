package gr.orthodox.synaxarion.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Warm liturgical fallback palette (Android < 12 or dynamic color off):
// burgundy (vestments), ochre gold (icon leaf), iconographic blue, cream parchment.

val LiturgicalLightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF7B1E2B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDAD9),
    onPrimaryContainer = Color(0xFF40000B),
    secondary = Color(0xFF7A5A10),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDEA0),
    onSecondaryContainer = Color(0xFF2A1D00),
    tertiary = Color(0xFF3F5F8A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD5E3FF),
    onTertiaryContainer = Color(0xFF001C3A),
    background = Color(0xFFFFF8F2),
    onBackground = Color(0xFF221A15),
    surface = Color(0xFFFFF8F2),
    onSurface = Color(0xFF221A15),
    surfaceVariant = Color(0xFFF2DFD6),
    onSurfaceVariant = Color(0xFF52443E),
    outline = Color(0xFF85736C),
    outlineVariant = Color(0xFFD7C2BA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFCF1EA),
    surfaceContainer = Color(0xFFF6EBE4),
    surfaceContainerHigh = Color(0xFFF0E5DE),
    surfaceContainerHighest = Color(0xFFEAE0D9),
)

val LiturgicalDarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFFFB3B5),
    onPrimary = Color(0xFF680018),
    primaryContainer = Color(0xFF8F2A36),
    onPrimaryContainer = Color(0xFFFFDAD9),
    secondary = Color(0xFFE9C26C),
    onSecondary = Color(0xFF3F2E00),
    secondaryContainer = Color(0xFF5B4300),
    onSecondaryContainer = Color(0xFFFFDEA0),
    tertiary = Color(0xFFA7C8FF),
    onTertiary = Color(0xFF08305A),
    tertiaryContainer = Color(0xFF264775),
    onTertiaryContainer = Color(0xFFD5E3FF),
    background = Color(0xFF1A120F),
    onBackground = Color(0xFFF0DFD8),
    surface = Color(0xFF1A120F),
    onSurface = Color(0xFFF0DFD8),
    surfaceVariant = Color(0xFF52443E),
    onSurfaceVariant = Color(0xFFD7C2BA),
    outline = Color(0xFFA08D86),
    outlineVariant = Color(0xFF52443E),
    surfaceContainerLowest = Color(0xFF140D0A),
    surfaceContainerLow = Color(0xFF221A16),
    surfaceContainer = Color(0xFF271E1A),
    surfaceContainerHigh = Color(0xFF322824),
    surfaceContainerHighest = Color(0xFF3D332F),
)

private val OledBlack = Color(0xFF000000)
private val OledCard = Color(0xFF121212)

/** Pure black backgrounds for OLED screens; cards and other containers use #121212. */
fun ColorScheme.toOled(): ColorScheme = copy(
    background = OledBlack,
    surface = OledBlack,
    surfaceDim = OledBlack,
    surfaceContainerLowest = OledBlack,
    surfaceContainerLow = OledCard,
    surfaceContainer = OledCard,
    surfaceContainerHigh = OledCard,
    surfaceContainerHighest = OledCard,
)
