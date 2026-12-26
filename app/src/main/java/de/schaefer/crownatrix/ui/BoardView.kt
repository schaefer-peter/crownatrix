package de.schaefer.crownatrix.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.schaefer.crownatrix.engine.Board
import de.schaefer.crownatrix.engine.CellState
import de.schaefer.crownatrix.ui.theme.Coral
import de.schaefer.crownatrix.ui.theme.Gold
import de.schaefer.crownatrix.ui.theme.Indigo
import de.schaefer.crownatrix.ui.theme.LocalBoardPalette
import de.schaefer.crownatrix.ui.theme.Sage
import de.schaefer.crownatrix.ui.theme.Teal
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

private enum class GestureResult { TAP, DRAG, CANCEL }

/** One piece of the win confetti, launched from the centre of the board. */
private class Confetti(val angle: Float, val speed: Float, val size: Float, val color: Color, val spin: Float)

/**
 * Cells swept along one row or column from the start cell to the end cell, ordered from the start
 * cell outwards. The first element is therefore always the cell the gesture started on, which
 * decides whether the swipe marks, clears, or toggles.
 */
internal fun lineCells(
    n: Int,
    startRow: Int,
    startCol: Int,
    endRow: Int,
    endCol: Int,
    horizontal: Boolean,
): List<Int> =
    if (horizontal) {
        if (endCol >= startCol) (startCol..endCol).map { startRow * n + it }
        else (startCol downTo endCol).map { startRow * n + it }
    } else {
        if (endRow >= startRow) (startRow..endRow).map { it * n + startCol }
        else (startRow downTo endRow).map { it * n + startCol }
    }

/** Regions, rows, and columns to highlight for a hint, plus the cells to emphasize in the detail stage. */
data class BoardHint(
    val regions: Set<Int> = emptySet(),
    val rows: Set<Int> = emptySet(),
    val columns: Set<Int> = emptySet(),
    val affectedRegions: Set<Int> = emptySet(),
    val affectedRows: Set<Int> = emptySet(),
    val affectedColumns: Set<Int> = emptySet(),
    val cells: Set<Int> = emptySet(),
)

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
    hint: BoardHint? = null,
) {
    val n = board.size
    // pointerInput is keyed only on (n, enabled), so read the latest board through this state.
    val currentBoard by rememberUpdatedState(board)
    val palette = LocalBoardPalette.current
    val density = LocalDensity.current
    val thin = with(density) { 1.dp.toPx() }
    val thick = with(density) { (if (n >= 9) 3.dp else 3.5.dp).toPx() }
    val minStroke = with(density) { 2.dp.toPx() }

    // Cells swept over during a swipe (applied as X marks on release).
    var preview by remember(board.puzzle) { mutableStateOf<List<Int>>(emptyList()) }

    // An animation progress (0→1) per cell that restarts when the cell state changes.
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

    // Win: a wave of light travels diagonally across the board.
    val wave = remember(board.puzzle) { Animatable(0f) }
    LaunchedEffect(won) {
        if (won) {
            wave.snapTo(0f)
            wave.animateTo(1f, tween(1100, easing = LinearEasing))
        }
    }

    // Win: a burst of confetti from the centre.
    val burst = remember(board.puzzle) { Animatable(0f) }
    LaunchedEffect(won) {
        if (won) {
            burst.snapTo(0f)
            burst.animateTo(1f, tween(1500))
        }
    }
    val confetti = remember(board.puzzle, palette) {
        val random = Random(7)
        val colors = listOf(Gold, Teal, Indigo, Coral, Sage, palette.highlight)
        List(30) {
            Confetti(
                angle = random.nextFloat() * 6.2831855f,
                speed = 0.5f + random.nextFloat() * 0.9f,
                size = 0.05f + random.nextFloat() * 0.06f,
                color = colors[random.nextInt(colors.size)],
                spin = (random.nextFloat() - 0.5f) * 8f,
            )
        }
    }

    // Hint: pulse the highlighted unit only while a hint is active.
    val hintPulse = remember(board.puzzle) { Animatable(1f) }
    val hintActive = hint != null
    LaunchedEffect(hintActive) {
        if (hintActive) {
            while (true) {
                hintPulse.animateTo(0.4f, tween(650))
                hintPulse.animateTo(1f, tween(650))
            }
        } else {
            hintPulse.snapTo(1f)
        }
    }

    Canvas(
        modifier = modifier
            .size(side)
            .shadow(10.dp, RoundedCornerShape(18.dp), clip = true)
            .pointerInput(n, enabled) {
                if (!enabled) return@pointerInput
                val cellPx = size.width / n.toFloat()
                fun clamp(v: Float) = (v / cellPx).toInt().coerceIn(0, n - 1)
                // Adds every cell along the segment from [from] to [to], so fast strokes skip none.
                fun addPath(from: Offset, to: Offset, add: (Int) -> Unit) {
                    val dx = to.x - from.x
                    val dy = to.y - from.y
                    val steps = max(1, (hypot(dx, dy) / (cellPx * 0.4f)).toInt())
                    for (s in 1..steps) {
                        val t = s.toFloat() / steps
                        add(clamp(from.y + dy * t) * n + clamp(from.x + dx * t))
                    }
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val startRow = clamp(down.position.y)
                    val startCol = clamp(down.position.x)
                    val startCell = startRow * n + startCol
                    val slop = viewConfiguration.touchSlop

                    // Phase 1: distinguish tap, long press, or start of a swipe.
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
                            // Starting on a crown: free brush that toggles every touched cell.
                            // Otherwise: lock the axis and sweep a whole row or column.
                            val brush = currentBoard[startCell] == CellState.QUEEN
                            var horizontal: Boolean? = null
                            var lastPos = down.position
                            val touched = linkedSetOf(startCell)
                            var swept = emptyList<Int>()
                            fun sweepTo(position: Offset): List<Int> = when (horizontal) {
                                true -> lineCells(n, startRow, startCol, startRow, clamp(position.x), true)
                                false -> lineCells(n, startRow, startCol, clamp(position.y), startCol, false)
                                null -> swept
                            }
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                // Read changedToUp() before consuming: it reports false once consumed.
                                val up = change.changedToUp()
                                change.consume()
                                if (brush) {
                                    addPath(lastPos, change.position) { touched += it }
                                    lastPos = change.position
                                    swept = touched.toList()
                                    preview = swept
                                } else {
                                    val dx = abs(change.position.x - down.position.x)
                                    val dy = abs(change.position.y - down.position.y)
                                    if (horizontal == null && (dx > slop || dy > slop)) horizontal = dx >= dy
                                    if (horizontal != null) {
                                        swept = sweepTo(change.position)
                                        preview = swept
                                    }
                                }
                                if (up) break
                            }
                            preview = emptyList()
                            if (brush || swept.size > 1) onSwipe(swept)
                        }
                    }
                }
            },
    ) {
        val cell = size.width / n
        val puzzle = board.puzzle
        val hintAlpha = hintPulse.value
        val inHintUnit: ((Int) -> Boolean)? = hint?.let { h ->
            if (h.regions.isEmpty() && h.rows.isEmpty() && h.columns.isEmpty()) {
                null
            } else {
                { i: Int -> puzzle.regionAt(i) in h.regions || i / n in h.rows || i % n in h.columns }
            }
        }
        val inAffectedUnit: ((Int) -> Boolean)? = hint?.let { h ->
            if (h.affectedRegions.isEmpty() && h.affectedRows.isEmpty() && h.affectedColumns.isEmpty()) {
                null
            } else {
                { i: Int -> puzzle.regionAt(i) in h.affectedRegions || i / n in h.affectedRows || i % n in h.affectedColumns }
            }
        }

        for (i in 0 until n * n) {
            val topLeft = Offset(i % n * cell, i / n * cell)
            drawRect(palette.regions[puzzle.regionAt(i) % palette.regions.size], topLeft, Size(cell, cell))
            if (i in errorCells) drawRect(palette.error.copy(alpha = 0.6f), topLeft, Size(cell, cell))
        }

        if (inAffectedUnit != null) {
            for (i in 0 until n * n) {
                if (inAffectedUnit(i)) {
                    val x = (i % n) * cell
                    val y = (i / n) * cell
                    drawRect(palette.hintAffected.copy(alpha = 0.12f * hintAlpha), Offset(x, y), Size(cell, cell))
                    // Diagonal hatch so affected units remain distinguishable without relying on colour alone.
                    val hatch = palette.hintAffected.copy(alpha = 0.22f * hintAlpha)
                    drawLine(hatch, Offset(x + cell * 0.18f, y + cell * 0.02f), Offset(x + cell * 0.98f, y + cell * 0.82f), thin)
                    drawLine(hatch, Offset(x + cell * 0.58f, y + cell * 0.02f), Offset(x + cell * 0.98f, y + cell * 0.42f), thin)
                }
            }
        }
        if (inHintUnit != null) {
            for (i in 0 until n * n) {
                if (inHintUnit(i)) {
                    drawRect(palette.hint.copy(alpha = 0.16f * hintAlpha), Offset(i % n * cell, i / n * cell), Size(cell, cell))
                }
            }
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

        if (inAffectedUnit != null) {
            drawUnitBorder(cell, n, palette.hintAffected.copy(alpha = hintAlpha), thick * 1.1f, inAffectedUnit, dashed = true)
        }
        if (inHintUnit != null) {
            drawUnitBorder(cell, n, palette.hint.copy(alpha = hintAlpha), thick * 1.3f, inHintUnit)
        }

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
                    palette.queenOutline.copy(alpha = alpha * 0.9f), minStroke * 0.75f,
                )
                CellState.EMPTY -> Unit
            }
        }

        for (i in hint?.cells.orEmpty()) {
            val inset = cell * 0.06f
            drawRoundRect(
                color = palette.hint.copy(alpha = hintAlpha),
                topLeft = Offset((i % n) * cell + inset, (i / n) * cell + inset),
                size = Size(cell - 2 * inset, cell - 2 * inset),
                cornerRadius = CornerRadius(cell * 0.16f),
                style = Stroke(max(cell * 0.05f, minStroke)),
            )
        }

        for (i in preview) {
            val center = Offset((i % n + 0.5f) * cell, (i / n + 0.5f) * cell)
            when (board[i]) {
                CellState.EMPTY -> drawCross(center, cell * 0.2f, max(cell * 0.08f, minStroke), palette.mark.copy(alpha = 0.5f))
                CellState.MARKED_X -> drawCircle(palette.mark.copy(alpha = 0.45f), cell * 0.28f, center, style = Stroke(max(cell * 0.05f, minStroke)))
                CellState.QUEEN -> Unit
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

        val bt = burst.value
        if (bt > 0f && bt < 1f) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val gravity = size.height * 1.4f
            val fade = (1f - bt).coerceIn(0f, 1f)
            for (piece in confetti) {
                val x = center.x + cos(piece.angle) * piece.speed * size.width * bt
                val y = center.y + sin(piece.angle) * piece.speed * size.height * 0.5f * bt + 0.5f * gravity * bt * bt
                val side = cell * piece.size * (1f - 0.35f * bt)
                rotate(degrees = piece.spin * bt * 90f, pivot = Offset(x, y)) {
                    drawRect(piece.color.copy(alpha = fade), Offset(x - side / 2f, y - side / 2f), Size(side, side))
                }
            }
        }
    }
}

private fun DrawScope.drawCross(center: Offset, half: Float, stroke: Float, color: Color) {
    drawLine(color, center - Offset(half, half), center + Offset(half, half), stroke, StrokeCap.Round)
    drawLine(color, center - Offset(half, -half), center + Offset(half, -half), stroke, StrokeCap.Round)
}

/** Draws the outline around every cell of a highlighted region, row, or column. */
private fun DrawScope.drawUnitBorder(
    cell: Float,
    n: Int,
    color: Color,
    width: Float,
    inUnit: (Int) -> Boolean,
    dashed: Boolean = false,
) {
    for (i in 0 until n * n) {
        if (!inUnit(i)) continue
        val r = i / n
        val c = i % n
        val x = c * cell
        val y = r * cell
        if (r == 0 || !inUnit(i - n)) drawBorderSegment(Offset(x, y), Offset(x + cell, y), color, width, dashed)
        if (r == n - 1 || !inUnit(i + n)) drawBorderSegment(Offset(x, y + cell), Offset(x + cell, y + cell), color, width, dashed)
        if (c == 0 || !inUnit(i - 1)) drawBorderSegment(Offset(x, y), Offset(x, y + cell), color, width, dashed)
        if (c == n - 1 || !inUnit(i + 1)) drawBorderSegment(Offset(x + cell, y), Offset(x + cell, y + cell), color, width, dashed)
    }
}

private fun DrawScope.drawBorderSegment(start: Offset, end: Offset, color: Color, width: Float, dashed: Boolean) {
    if (!dashed) {
        drawLine(color, start, end, width)
        return
    }
    val dx = end.x - start.x
    val dy = end.y - start.y
    val length = hypot(dx, dy)
    if (length <= 0f) return
    val dash = width * 2.6f
    val gap = width * 2.2f
    var pos = 0f
    while (pos < length) {
        val segmentEnd = minOf(pos + dash, length)
        val from = Offset(start.x + dx * (pos / length), start.y + dy * (pos / length))
        val to = Offset(start.x + dx * (segmentEnd / length), start.y + dy * (segmentEnd / length))
        drawLine(color, from, to, width, StrokeCap.Round)
        pos += dash + gap
    }
}

/** Crown with a thin outline so it stays legible on every region color. */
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
