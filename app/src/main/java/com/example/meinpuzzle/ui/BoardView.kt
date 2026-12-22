package com.example.meinpuzzle.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.meinpuzzle.engine.Board
import com.example.meinpuzzle.engine.CellState
import com.example.meinpuzzle.ui.theme.LocalBoardPalette
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.max

private enum class GestureResult { TAP, DRAG, CANCEL }

@Composable
fun BoardView(
    board: Board,
    errorCells: Set<Int>,
    enabled: Boolean,
    won: Boolean,
    side: Dp,
    onTap: (Int) -> Unit,
    onLongPress: (Int) -> Unit,
    onSwipe: (List<Int>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val n = board.size
    val palette = LocalBoardPalette.current
    val density = LocalDensity.current
    val thin = with(density) { 1.dp.toPx() }
    val thick = with(density) { (if (n >= 9) 3.dp else 3.5.dp).toPx() }
    val minStroke = with(density) { 2.dp.toPx() }

    // Während des Wischens überstrichene Zellen (werden beim Loslassen als X übernommen).
    var preview by remember(board.puzzle) { mutableStateOf<List<Int>>(emptyList()) }

    // Pro Zelle ein Animationsfortschritt (0→1), der beim Wechsel des Zellzustands neu startet.
    val cellAnims = remember(board.puzzle) { List(n * n) { Animatable(1f) } }
    val previous = remember(board.puzzle) { arrayOf(board.cells) }
    LaunchedEffect(board.cells) {
        val old = previous[0]
        previous[0] = board.cells
        for (i in board.cells.indices) {
            if (board.cells[i] != old[i] && board.cells[i] != CellState.EMPTY) {
                launch {
                    cellAnims[i].snapTo(0f)
                    cellAnims[i].animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                }
            }
        }
    }

    // Gewinn: eine Lichtwelle läuft diagonal über das Feld.
    val wave = remember(board.puzzle) { Animatable(0f) }
    LaunchedEffect(won) {
        if (won) {
            wave.snapTo(0f)
            wave.animateTo(1f, tween(1100, easing = LinearEasing))
        }
    }

    Canvas(
        modifier = modifier
            .size(side)
            .pointerInput(n, enabled) {
                if (!enabled) return@pointerInput
                val cellPx = size.width / n.toFloat()
                fun clamp(v: Float) = (v / cellPx).toInt().coerceIn(0, n - 1)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val startRow = clamp(down.position.y)
                    val startCol = clamp(down.position.x)
                    val startCell = startRow * n + startCol
                    val slop = viewConfiguration.touchSlop

                    // Phase 1: Tippen, langer Druck oder Beginn eines Wischens unterscheiden.
                    val outcome = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        var result = GestureResult.CANCEL
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                            if (change == null) break
                            if (change.changedToUp()) { change.consume(); result = GestureResult.TAP; break }
                            if ((change.position - down.position).getDistance() > slop) { result = GestureResult.DRAG; break }
                        }
                        result
                    }
                    when (outcome) {
                        null -> {
                            onLongPress(startCell)
                            waitForUpOrCancellation()
                        }
                        GestureResult.TAP -> onTap(startCell)
                        GestureResult.CANCEL -> Unit
                        GestureResult.DRAG -> {
                            // Phase 2: Achse bei der ersten Bewegung festlegen, überstrichene Zellen als Vorschau sammeln.
                            var horizontal: Boolean? = null
                            var swept = emptyList<Int>()
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (change.changedToUp()) { change.consume(); break }
                                val dx = abs(change.position.x - down.position.x)
                                val dy = abs(change.position.y - down.position.y)
                                if (horizontal == null && (dx > slop || dy > slop)) horizontal = dx >= dy
                                val h = horizontal ?: continue
                                change.consume()
                                swept = if (h) {
                                    val c = clamp(change.position.x)
                                    (minOf(startCol, c)..maxOf(startCol, c)).map { startRow * n + it }
                                } else {
                                    val r = clamp(change.position.y)
                                    (minOf(startRow, r)..maxOf(startRow, r)).map { it * n + startCol }
                                }
                                preview = swept
                            }
                            preview = emptyList()
                            if (swept.size > 1) onSwipe(swept)
                        }
                    }
                }
            },
    ) {
        val cell = size.width / n
        val puzzle = board.puzzle

        for (i in 0 until n * n) {
            val topLeft = Offset(i % n * cell, i / n * cell)
            drawRect(palette.regions[puzzle.regionAt(i) % palette.regions.size], topLeft, Size(cell, cell))
            if (i in errorCells) drawRect(palette.error.copy(alpha = 0.6f), topLeft, Size(cell, cell))
        }

        for (k in 1 until n) {
            drawLine(palette.innerLine, Offset(k * cell, 0f), Offset(k * cell, size.height), thin)
            drawLine(palette.innerLine, Offset(0f, k * cell), Offset(size.width, k * cell), thin)
        }
        for (r in 0 until n) for (c in 0 until n) {
            val region = puzzle.regionAt(r, c)
            if (c + 1 < n && puzzle.regionAt(r, c + 1) != region) {
                drawLine(palette.line, Offset((c + 1) * cell, r * cell - thick / 2), Offset((c + 1) * cell, (r + 1) * cell + thick / 2), thick)
            }
            if (r + 1 < n && puzzle.regionAt(r + 1, c) != region) {
                drawLine(palette.line, Offset(c * cell - thick / 2, (r + 1) * cell), Offset((c + 1) * cell + thick / 2, (r + 1) * cell), thick)
            }
        }
        drawRect(palette.line, Offset(thick / 2, thick / 2), Size(size.width - thick, size.height - thick), style = Stroke(thick))

        for (i in 0 until n * n) {
            val state = board[i]
            if (state == CellState.EMPTY) continue
            val center = Offset((i % n + 0.5f) * cell, (i / n + 0.5f) * cell)
            val p = cellAnims[i].value
            val scale = 0.3f + 0.7f * p
            val alpha = p.coerceIn(0f, 1f)
            when (state) {
                CellState.MARKED_X -> drawCross(center, cell * 0.2f * scale, max(cell * 0.08f, minStroke), palette.mark.copy(alpha = 0.85f * alpha))
                CellState.QUEEN -> drawCrown(
                    center, cell * 0.68f * scale,
                    (if (i in errorCells) palette.queenOnError else palette.queen).copy(alpha = alpha),
                    palette.line.copy(alpha = alpha * 0.9f), minStroke * 0.75f,
                )
                CellState.EMPTY -> Unit
            }
        }

        for (i in preview) {
            if (board[i] == CellState.EMPTY) {
                val center = Offset((i % n + 0.5f) * cell, (i / n + 0.5f) * cell)
                drawCross(center, cell * 0.2f, max(cell * 0.08f, minStroke), palette.mark.copy(alpha = 0.5f))
            }
        }

        val w = wave.value
        if (w > 0f && w < 1f) {
            val front = w * (2 * n + 4) - 2
            for (i in 0 until n * n) {
                val d = abs((i / n + i % n) - front)
                if (d < 2.5f) {
                    drawRect(
                        palette.highlight.copy(alpha = 0.55f * (1 - d / 2.5f)),
                        Offset(i % n * cell, i / n * cell), Size(cell, cell),
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawCross(center: Offset, half: Float, stroke: Float, color: Color) {
    drawLine(color, center - Offset(half, half), center + Offset(half, half), stroke, StrokeCap.Round)
    drawLine(color, center - Offset(half, -half), center + Offset(half, -half), stroke, StrokeCap.Round)
}

/** Krone mit dünner Kontur, damit sie auf jeder Regionsfarbe lesbar bleibt. */
private fun DrawScope.drawCrown(center: Offset, w: Float, fill: Color, outline: Color, outlineWidth: Float) {
    val h = w * 0.78f
    val left = center.x - w / 2
    val top = center.y - h / 2
    val bottom = top + h
    val path = Path().apply {
        moveTo(left, bottom)
        lineTo(left, top + h * 0.15f)
        lineTo(left + w * 0.27f, top + h * 0.55f)
        lineTo(center.x, top)
        lineTo(left + w * 0.73f, top + h * 0.55f)
        lineTo(left + w, top + h * 0.15f)
        lineTo(left + w, bottom)
        close()
    }
    drawPath(path, fill)
    drawPath(path, outline, style = Stroke(outlineWidth, join = StrokeJoin.Round))
}
