package com.example.comptasx.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color

enum class ThemeMode { LIGHT, DARK, SYSTEM }

private val LightColors = lightColorScheme(
    primary = Indigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE1DFFF),
    onPrimaryContainer = Color(0xFF1A0B99),
    tertiary = Color(0xFF006C4C),
    tertiaryContainer = Color(0xFF6FFBBE),
    onTertiaryContainer = Color(0xFF002114),
    background = Color(0xFFF8F9FF),
    onBackground = Color(0xFF0B1C30),
    surface = Color.White,
    onSurface = Color(0xFF0B1C30),
    surfaceVariant = Color(0xFFEFF4FF),
    onSurfaceVariant = Color(0xFF464555),
    outline = Color(0xFF777587),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A)
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFFC3C0FF),
    onPrimary = Color(0xFF1D00A5),
    primaryContainer = Color(0xFF2A1FA0),
    onPrimaryContainer = Color(0xFFE1DFFF),
    tertiary = Color(0xFF4EDEA3),
    tertiaryContainer = Color(0xFF005236),
    onTertiaryContainer = Color(0xFF6FFBBE),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE5EEFF),
    surface = Color(0xFF141B2D),
    onSurface = Color(0xFFE5EEFF),
    surfaceVariant = Color(0xFF1F2A44),
    onSurfaceVariant = Color(0xFFC7C4D8),
    outline = Color(0xFF918FA0),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

    /* Other default colors to override
    background = Color(0xFFFFFBFE),
    surface = Color(0xFFFFFBFE),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Color(0xFF1C1B1F),
    onSurface = Color(0xFF1C1B1F),
    */

@Composable
fun CompTasxTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = Typography,
        content = content
    )
}