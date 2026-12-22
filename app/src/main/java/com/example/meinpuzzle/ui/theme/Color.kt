package com.example.meinpuzzle.ui.theme

import androidx.compose.ui.graphics.Color

val Indigo40 = Color(0xFF3F51B5)
val Indigo80 = Color(0xFFB6C1FF)
val Slate40 = Color(0xFF545F71)
val Slate80 = Color(0xFFBDC7DC)
val Amber40 = Color(0xFF8A5100)
val Amber80 = Color(0xFFFFB86B)

val HeartRed = Color(0xFFD32F2F)
val HeartRedDark = Color(0xFFEF6B6B)

/** Farben des Spielfelds; Hell- und Dunkelvariante. */
class BoardPalette(
    val regions: List<Color>,
    val line: Color,
    val innerLine: Color,
    val mark: Color,
    val queen: Color,
    val queenOnError: Color,
    val error: Color,
    val highlight: Color,
)

/** Zehn klar unterscheidbare Pastellfarben, kontrastreich zu schwarzen Linien und Figuren. */
val LightBoardPalette = BoardPalette(
    regions = listOf(
        Color(0xFFFFB74D), // orange
        Color(0xFF81C784), // grün
        Color(0xFF64B5F6), // blau
        Color(0xFFF06292), // pink
        Color(0xFFFFF176), // gelb
        Color(0xFFBA68C8), // violett
        Color(0xFF4DD0E1), // türkis
        Color(0xFFE57373), // rot
        Color(0xFFBCAAA4), // braun/beige
        Color(0xFFCFD8DC), // grau
    ),
    line = Color(0xFF111111),
    innerLine = Color(0x73111111),
    mark = Color(0xFF111111),
    queen = Color(0xFF111111),
    queenOnError = Color.White,
    error = Color(0xFFE53935),
    highlight = Color(0xFFFFFFFF),
)

/** Gedämpfte, augenfreundliche Töne mit hellen Linien/Figuren für starken Kontrast. */
val DarkBoardPalette = BoardPalette(
    regions = listOf(
        Color(0xFFA0662A), // orange
        Color(0xFF3C8A48), // grün
        Color(0xFF3A63A0), // blau
        Color(0xFF9A3F66), // pink
        Color(0xFF8F8530), // gelb
        Color(0xFF6A44A0), // violett
        Color(0xFF2F8585), // türkis
        Color(0xFF9A3C38), // rot
        Color(0xFF6B5A50), // braun
        Color(0xFF5F6670), // grau
    ),
    line = Color(0xFFF2EEE4),
    innerLine = Color(0x66F2EEE4),
    mark = Color(0xFFF2EEE4),
    queen = Color(0xFFFFE9A8),
    queenOnError = Color.White,
    error = Color(0xFFFF5252),
    highlight = Color(0xFFFFE9A8),
)
