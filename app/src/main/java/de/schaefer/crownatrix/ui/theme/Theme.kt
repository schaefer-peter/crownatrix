package de.schaefer.crownatrix.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import de.schaefer.crownatrix.BoardStyle

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF5BD6C9),
    onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF1E5E56),
    onPrimaryContainer = Color(0xFFB7E9E2),
    secondary = Color(0xFFBFC0FF),
    onSecondary = Color(0xFF25266E),
    secondaryContainer = Color(0xFF3B3C8C),
    onSecondaryContainer = Color(0xFFE0E0FF),
    tertiary = Gold,
    onTertiary = Color(0xFF3A2E00),
    background = NavyDeep,
    onBackground = Color(0xFFE3E3DD),
    surface = NavyDeep,
    onSurface = Color(0xFFE3E3DD),
    surfaceVariant = Color(0xFF2A3038),
    onSurfaceVariant = Color(0xFFC3C7C0),
    outline = Color(0xFF8C9088),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val LightColorScheme = lightColorScheme(
    primary = TealDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB7E9E2),
    onPrimaryContainer = Color(0xFF00382F),
    secondary = IndigoDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E0FF),
    onSecondaryContainer = Color(0xFF1B1B5E),
    tertiary = GoldDeep,
    onTertiary = Color.White,
    background = Cream,
    onBackground = Color(0xFF1B1C18),
    surface = Cream,
    onSurface = Color(0xFF1B1C18),
    surfaceVariant = Color(0xFFE7E3DA),
    onSurfaceVariant = Color(0xFF4A4A44),
    outline = Color(0xFF7A7A72),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

@Composable
fun CrownatrixTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    boardStyle: BoardStyle = BoardStyle.CLASSIC,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
    ) {
        val palette = remember(boardStyle, darkTheme) { boardPalette(boardStyle, darkTheme) }
        CompositionLocalProvider(LocalBoardPalette provides palette) {
            content()
        }
    }
}

val LocalBoardPalette = staticCompositionLocalOf { LightBoardPalette }
