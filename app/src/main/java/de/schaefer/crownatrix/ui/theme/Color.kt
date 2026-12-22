package de.schaefer.crownatrix.ui.theme

import androidx.compose.ui.graphics.Color

val Indigo40 = Color(0xFF3F51B5)
val Indigo80 = Color(0xFFB6C1FF)
val Slate40 = Color(0xFF545F71)
val Slate80 = Color(0xFFBDC7DC)
val Amber40 = Color(0xFF8A5100)
val Amber80 = Color(0xFFFFB86B)

val HeartRed = Color(0xFFD32F2F)
val HeartRedDark = Color(0xFFEF6B6B)

/** Background of the app logo tile (matches the launcher icon background). */
val LogoBackground = Color(0xFF1A202C)

/** Board colors; light and dark variants. */
class BoardPalette(
    val regions: List<Color>,
    val line: Color,
    val innerLine: Color,
    val mark: Color,
    val queen: Color,
    val queenOnError: Color,
    val error: Color,
    val highlight: Color,
    val hint: Color,
)

/** Ten clearly distinguishable pastel colors with strong contrast to black lines and crowns. */
val LightBoardPalette = BoardPalette(
    regions = listOf(
        Color(0xFFFFB74D), // orange
        Color(0xFF81C784), // green
        Color(0xFF64B5F6), // blue
        Color(0xFFF06292), // pink
        Color(0xFFFFF176), // yellow
        Color(0xFFBA68C8), // purple
        Color(0xFF4DD0E1), // teal
        Color(0xFFE57373), // red
        Color(0xFFBCAAA4), // brown/beige
        Color(0xFFCFD8DC), // grau
    ),
    line = Color(0xFF111111),
    innerLine = Color(0x73111111),
    mark = Color(0xFF111111),
    queen = Color(0xFF111111),
    queenOnError = Color.White,
    error = Color(0xFFE53935),
    highlight = Color(0xFFFFFFFF),
    hint = Color(0xFF2962FF),
)

/** Muted, easy-on-the-eyes tones with light lines/crowns for strong contrast. */
val DarkBoardPalette = BoardPalette(
    regions = listOf(
        Color(0xFFA0662A), // orange
        Color(0xFF3C8A48), // green
        Color(0xFF3A63A0), // blue
        Color(0xFF9A3F66), // pink
        Color(0xFF8F8530), // yellow
        Color(0xFF6A44A0), // purple
        Color(0xFF2F8585), // teal
        Color(0xFF9A3C38), // red
        Color(0xFF6B5A50), // brown
        Color(0xFF5F6670), // grau
    ),
    line = Color(0xFFF2EEE4),
    innerLine = Color(0x66F2EEE4),
    mark = Color(0xFFF2EEE4),
    queen = Color(0xFFFFE9A8),
    queenOnError = Color.White,
    error = Color(0xFFFF5252),
    highlight = Color(0xFFFFE9A8),
    hint = Color(0xFF8AB4F8),
)
