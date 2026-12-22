package de.schaefer.crownatrix.ui.theme

import androidx.compose.ui.graphics.Color

// Brand palette, derived from the app icon.
val Teal = Color(0xFF2EC4B6)
val TealDeep = Color(0xFF12968A)
val Indigo = Color(0xFF6366F1)
val IndigoDeep = Color(0xFF5B5BE0)
val Gold = Color(0xFFF5C542)
val GoldDeep = Color(0xFF9A7B00)
val Coral = Color(0xFFF4978E)
val Sage = Color(0xFFA3B899)
val Navy = Color(0xFF1A202C)
val NavyDeep = Color(0xFF12161E)
val Cream = Color(0xFFF6F4EF)

val HeartRed = Color(0xFFE0413A)
val HeartRedDark = Color(0xFFFF6B5E)

/** Background of the app logo tile (matches the launcher icon background). */
val LogoBackground = Color(0xFF1A202C)

/** Board colors; light and dark variants. */
class BoardPalette(
    val regions: List<Color>,
    val line: Color,
    val innerLine: Color,
    val mark: Color,
    val queen: Color,
    val queenOutline: Color,
    val queenOnError: Color,
    val error: Color,
    val highlight: Color,
    val hint: Color,
)

/** Ten harmonious pastels; a dark line and a gold crown keep everything readable. */
val LightBoardPalette = BoardPalette(
    regions = listOf(
        Color(0xFF9FD8D2), // teal
        Color(0xFFB3B4F0), // indigo
        Color(0xFFF6B3AB), // coral
        Color(0xFFBFD6B2), // sage
        Color(0xFFF2DA96), // gold
        Color(0xFFD6BEE9), // lavender
        Color(0xFFA9CDEB), // sky
        Color(0xFFF2C6D9), // pink
        Color(0xFFDCC9B0), // sand
        Color(0xFFC9CED6), // grey
    ),
    line = Color(0xFF23272E),
    innerLine = Color(0x4023272E),
    mark = Color(0xFF23272E),
    queen = Color(0xFFD99A00),
    queenOutline = Color(0xFF3A2E00),
    queenOnError = Color.White,
    error = Color(0xFFE5533D),
    highlight = Color(0xFFFFFFFF),
    hint = Color(0xFF3F6BF0),
)

/** Muted, easy-on-the-eyes tones with light lines for strong contrast. */
val DarkBoardPalette = BoardPalette(
    regions = listOf(
        Color(0xFF2E7D75), // teal
        Color(0xFF565AA0), // indigo
        Color(0xFF97594F), // coral
        Color(0xFF5E7A4F), // sage
        Color(0xFF8A7A2B), // gold
        Color(0xFF6B5388), // lavender
        Color(0xFF3D6787), // sky
        Color(0xFF8A5568), // pink
        Color(0xFF6E5C45), // sand
        Color(0xFF565B62), // grey
    ),
    line = Color(0xFFF2EEE4),
    innerLine = Color(0x66F2EEE4),
    mark = Color(0xFFF2EEE4),
    queen = Color(0xFFF5C542),
    queenOutline = Color(0xFF3A2E00),
    queenOnError = Color.White,
    error = Color(0xFFFF6B5E),
    highlight = Color(0xFFF5C542),
    hint = Color(0xFF8AB4F8),
)
