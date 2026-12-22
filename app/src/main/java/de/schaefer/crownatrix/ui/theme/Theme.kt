package de.schaefer.crownatrix.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Indigo80,
    secondary = Slate80,
    tertiary = Amber80,
    background = Color(0xFF121418),
    surface = Color(0xFF121418),
)

private val LightColorScheme = lightColorScheme(
    primary = Indigo40,
    secondary = Slate40,
    tertiary = Amber40,
    background = Color(0xFFF7F7FA),
    surface = Color(0xFFF7F7FA),
)

@Composable
fun CrownatrixTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
    ) {
        CompositionLocalProvider(LocalBoardPalette provides if (darkTheme) DarkBoardPalette else LightBoardPalette) {
            content()
        }
    }
}

val LocalBoardPalette = staticCompositionLocalOf { LightBoardPalette }
