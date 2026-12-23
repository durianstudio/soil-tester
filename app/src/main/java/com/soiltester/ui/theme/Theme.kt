package com.soiltester.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Linang palette — forest green on a warm off-white, soil browns for illustration.
private val Forest = Color(0xFF1F5B3A)
private val ForestDeep = Color(0xFF0E3A22)
private val Paper = Color(0xFFEDEFE8)
private val Ink = Color(0xFF18211B)
private val InkMuted = Color(0xFF5C655E)

private val LightColors = lightColorScheme(
    primary = Forest,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDEFE3),
    onPrimaryContainer = ForestDeep,
    secondary = Color(0xFF8A6A4A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEFE4D6),
    onSecondaryContainer = Color(0xFF3A2A1A),
    tertiary = Color(0xFF3E6A8A),
    background = Paper,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF3F4EF),
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F7F3),
    surfaceContainer = Color(0xFFF1F2EE),
    surfaceContainerHigh = Color(0xFFEBEDE7),
    surfaceContainerHighest = Color(0xFFE5E7E0),
    outline = Color(0xFFCDD1C8),
    outlineVariant = Color(0xFFE3E5DE),
    error = Color(0xFFA53A1C),
    errorContainer = Color(0xFFF7DDD3),
    onErrorContainer = Color(0xFF5A1D0C),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FD1A9),
    onPrimary = Color(0xFF0B2E1B),
    primaryContainer = Forest,
    onPrimaryContainer = Color(0xFFCDEBD8),
    secondary = Color(0xFFD2B79A),
    onSecondary = Color(0xFF3A2A1A),
    secondaryContainer = Color(0xFF4A3A2A),
    onSecondaryContainer = Color(0xFFEFE4D6),
    tertiary = Color(0xFF9CC3E0),
    background = Color(0xFF141814),
    onBackground = Color(0xFFE4E8E2),
    surface = Color(0xFF1D221E),
    onSurface = Color(0xFFE4E8E2),
    surfaceVariant = Color(0xFF252B26),
    onSurfaceVariant = Color(0xFFA9B1AA),
    surfaceContainerLowest = Color(0xFF111411),
    surfaceContainerLow = Color(0xFF1A1F1B),
    surfaceContainer = Color(0xFF1D221E),
    surfaceContainerHigh = Color(0xFF252B26),
    surfaceContainerHighest = Color(0xFF2E352F),
    outline = Color(0xFF3C443E),
    outlineVariant = Color(0xFF2A302B),
    error = Color(0xFFF0A48A),
    errorContainer = Color(0xFF45231A),
    onErrorContainer = Color(0xFFF7DDD3),
)

/** Status and illustration colours that Material's scheme has no slot for. */
@Immutable
data class LinangColors(
    val good: Color,
    val goodContainer: Color,
    val goodBand: Color,
    val fair: Color,
    val fairAccent: Color,
    val fairContainer: Color,
    val care: Color,
    val careContainer: Color,
    val track: Color,
    val hairline: Color,
    val soilTop: Color,
    val soilMid: Color,
    val soilDeep: Color,
    val probeLeg: Color,
    val water: Color,
    val heat: Color,
    val charge: Color,
)

private val LightLinang = LinangColors(
    good = Forest,
    goodContainer = Color(0xFFDDEFE3),
    goodBand = Color(0xFFA5D3B6),
    fair = Color(0xFF8F5B00),
    fairAccent = Color(0xFFC07A10),
    fairContainer = Color(0xFFFAEACB),
    care = Color(0xFFA53A1C),
    careContainer = Color(0xFFF7DDD3),
    track = Color(0xFFEDEEE9),
    hairline = Color(0xFFE6E8E2),
    soilTop = Color(0xFFCDB797),
    soilMid = Color(0xFFBA9E7A),
    soilDeep = Color(0xFFA88A66),
    probeLeg = Color(0xFF5E6660),
    water = Color(0xFF2F5FA8),
    heat = Color(0xFFB4531A),
    charge = Color(0xFF5A4FB0),
)

private val DarkLinang = LinangColors(
    good = Color(0xFF8FD1A9),
    goodContainer = Color(0xFF203A2A),
    goodBand = Color(0xFF2F6B47),
    fair = Color(0xFFE6B465),
    fairAccent = Color(0xFFE0A040),
    fairContainer = Color(0xFF3D2F14),
    care = Color(0xFFF0A48A),
    careContainer = Color(0xFF45231A),
    track = Color(0xFF2A302B),
    hairline = Color(0xFF2A302B),
    soilTop = Color(0xFF6B5A44),
    soilMid = Color(0xFF5C4C38),
    soilDeep = Color(0xFF4D3F2E),
    probeLeg = Color(0xFF9AA39C),
    water = Color(0xFF8FB4F0),
    heat = Color(0xFFF0A070),
    charge = Color(0xFFB2A8F0),
)

val LocalLinangColors = staticCompositionLocalOf { LightLinang }

object Linang {
    val colors: LinangColors
        @Composable @ReadOnlyComposable get() = LocalLinangColors.current
}

@Composable
fun SoilTesterTheme(
    darkModeSetting: String = "system",
    content: @Composable () -> Unit
) {
    val darkTheme = when (darkModeSetting) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) DarkColors else LightColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            @Suppress("DEPRECATION")
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalLinangColors provides if (darkTheme) DarkLinang else LightLinang) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}
