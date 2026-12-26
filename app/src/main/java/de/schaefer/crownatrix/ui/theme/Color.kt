package de.schaefer.crownatrix.ui.theme

import androidx.compose.ui.graphics.Color
import de.schaefer.crownatrix.BoardStyle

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
    val hintAffected: Color,
)

private val classicLight = listOf(
    Color(0xFF9FD8D2), Color(0xFFB3B4F0), Color(0xFFF6B3AB), Color(0xFFBFD6B2), Color(0xFFF2DA96),
    Color(0xFFD6BEE9), Color(0xFFA9CDEB), Color(0xFFF2C6D9), Color(0xFFDCC9B0), Color(0xFFC9CED6),
)
private val classicDark = listOf(
    Color(0xFF2E7D75), Color(0xFF565AA0), Color(0xFF97594F), Color(0xFF5E7A4F), Color(0xFF8A7A2B),
    Color(0xFF6B5388), Color(0xFF3D6787), Color(0xFF8A5568), Color(0xFF6E5C45), Color(0xFF565B62),
)
private val monoLight = listOf(
    Color(0xFFF4F4F4), Color(0xFFE6E6E6), Color(0xFFD8D8D8), Color(0xFFCACACA), Color(0xFFBCBCBC),
    Color(0xFFAEAEAE), Color(0xFFA0A0A0), Color(0xFF929292), Color(0xFF848484), Color(0xFF767676),
)
private val monoDark = listOf(
    Color(0xFF3C3C3C), Color(0xFF474747), Color(0xFF525252), Color(0xFF5D5D5D), Color(0xFF686868),
    Color(0xFF737373), Color(0xFF7E7E7E), Color(0xFF898989), Color(0xFF949494), Color(0xFF9F9F9F),
)
private val pastelLight = listOf(
    Color(0xFFCDBBEC), Color(0xFFA9D4F0), Color(0xFFF7C7B8), Color(0xFFC6E4B8), Color(0xFFF5E39E),
    Color(0xFFF0B8D4), Color(0xFFA9E5DC), Color(0xFFD9C3A6), Color(0xFFC9C2E8), Color(0xFFD3DAE0),
)
private val pastelDark = listOf(
    Color(0xFF5A4E7A), Color(0xFF3F6480), Color(0xFF8A5E52), Color(0xFF4E6E44), Color(0xFF7A6E3A),
    Color(0xFF7A4E66), Color(0xFF3E6E68), Color(0xFF6A5642), Color(0xFF5A5478), Color(0xFF5A626A),
)
private val vividLight = listOf(
    Color(0xFFFF8FA3), Color(0xFF8AC6FF), Color(0xFF9BE8B8), Color(0xFFFFD98A), Color(0xFFC6A8FF),
    Color(0xFF8FE0E0), Color(0xFFFFB38A), Color(0xFFF2A8E0), Color(0xFFD8E88A), Color(0xFFA8C0D8),
)
private val vividDark = listOf(
    Color(0xFFD15C6E), Color(0xFF3F7FBF), Color(0xFF4FA070), Color(0xFFC9A23A), Color(0xFF8A6ED0),
    Color(0xFF3F9E9E), Color(0xFFC9764A), Color(0xFFC06CA8), Color(0xFF9AA83F), Color(0xFF5F7E96),
)

private fun regionsFor(style: BoardStyle, dark: Boolean): List<Color> = when (style) {
    BoardStyle.CLASSIC -> if (dark) classicDark else classicLight
    BoardStyle.MONO -> if (dark) monoDark else monoLight
    BoardStyle.PASTEL -> if (dark) pastelDark else pastelLight
    BoardStyle.VIVID -> if (dark) vividDark else vividLight
}

/** Ten harmonious pastels; a dark line and a gold crown keep everything readable. */
val LightBoardPalette = BoardPalette(
    regions = classicLight,
    line = Color(0xFF23272E),
    innerLine = Color(0x4023272E),
    mark = Color(0xFF23272E),
    queen = Color(0xFFD99A00),
    queenOutline = Color(0xFF3A2E00),
    queenOnError = Color.White,
    error = Color(0xFFE5533D),
    highlight = Color(0xFFFFFFFF),
    hint = Color(0xFF3F6BF0),
    hintAffected = Color(0xFF9C4DCC),
)

/** Muted, easy-on-the-eyes tones with light lines for strong contrast. */
val DarkBoardPalette = BoardPalette(
    regions = classicDark,
    line = Color(0xFFF2EEE4),
    innerLine = Color(0x66F2EEE4),
    mark = Color(0xFFF2EEE4),
    queen = Color(0xFFF5C542),
    queenOutline = Color(0xFF3A2E00),
    queenOnError = Color.White,
    error = Color(0xFFFF6B5E),
    highlight = Color(0xFFF5C542),
    hint = Color(0xFF8AB4F8),
    hintAffected = Color(0xFFD4A5FF),
)

/** The board palette for a cosmetic [style] in light or dark mode. */
fun boardPalette(style: BoardStyle, dark: Boolean): BoardPalette {
    val base = if (dark) DarkBoardPalette else LightBoardPalette
    return BoardPalette(
        regions = regionsFor(style, dark),
        line = base.line,
        innerLine = base.innerLine,
        mark = base.mark,
        queen = base.queen,
        queenOutline = base.queenOutline,
        queenOnError = base.queenOnError,
        error = base.error,
        highlight = base.highlight,
        hint = base.hint,
        hintAffected = base.hintAffected,
    )
}
