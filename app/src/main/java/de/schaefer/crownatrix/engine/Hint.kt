package de.schaefer.crownatrix.engine

/** What the player should do with the cells a [Hint] points at. */
enum class HintAction { PLACE_CROWN, MARK_X, REMOVE_CROWN, REMOVE_X, WARN }

/** The kind of unit a hint refers to. */
enum class HintTarget { REGION, ROW, COLUMN }

/** The deduction pattern behind a [Hint]; lets the UI explain it in the user's language. */
enum class HintReason {
    /** A region, row, or column has exactly one free, conflict-free cell left. */
    SINGLE_CANDIDATE,

    /** Every possible cell of a region lies in one row or column. */
    REGION_TO_LINE_ELIMINATION,

    /** Every possible cell of a row or column lies in one region. */
    LINE_TO_REGION_ELIMINATION,

    /** Two regions are both confined to the same two rows (or columns). */
    PAIR_REGIONS_TO_LINES_ELIMINATION,

    /** Two rows (or columns) are both confined to the same two regions. */
    PAIR_LINES_TO_REGIONS_ELIMINATION,

    /** A placed crown is not part of the unique solution. */
    WRONG_CROWN,

    /** An X mark blocks a cell of the unique solution. */
    WRONG_MARK,

    /** The board can no longer be completed for another reason. */
    INCONSISTENT,

    /** No simple pattern applies; a cell of the unique solution is revealed. */
    SOLUTION_FALLBACK,
}

/** A region, row, or column identified by its kind and index. */
data class HintUnit(val kind: HintTarget, val index: Int)

/**
 * A single, followable hint for the current board.
 *
 * @param action what to do with [targetCells]
 * @param reason the deduction that produced the hint
 * @param highlight the units that justify the hint (highlighted first)
 * @param affected the units whose remaining cells are crossed out (elimination hints)
 * @param targetCells the cells the hint acts on: the crown cell, or the cells to cross out
 */
data class Hint(
    val action: HintAction,
    val reason: HintReason,
    val highlight: List<HintUnit>,
    val affected: List<HintUnit> = emptyList(),
    val targetCells: List<Int>,
) {
    /**
     * Narrows this hint after a board move. If the move completed some target cells, the hint is
     * returned with only the remaining targets. If nothing changed, a target was changed into an
     * unexpected state, or all targets are complete, the hint is cleared.
     */
    fun afterMove(board: Board): Hint? {
        if (targetCells.isEmpty()) return null
        val remaining = ArrayList<Int>()
        for (cell in targetCells) {
            val stillNeeded = when (action) {
                HintAction.PLACE_CROWN -> when (board[cell]) {
                    CellState.EMPTY -> true
                    CellState.QUEEN -> false
                    else -> return null
                }
                HintAction.MARK_X -> when (board[cell]) {
                    CellState.EMPTY -> true
                    CellState.MARKED_X -> false
                    else -> return null
                }
                HintAction.REMOVE_CROWN -> when (board[cell]) {
                    CellState.QUEEN -> true
                    CellState.EMPTY -> false
                    else -> return null
                }
                HintAction.REMOVE_X -> when (board[cell]) {
                    CellState.MARKED_X -> true
                    CellState.EMPTY -> false
                    else -> return null
                }
                HintAction.WARN -> return null
            }
            if (stillNeeded) remaining += cell
        }
        if (remaining.isEmpty() || remaining.size == targetCells.size) return null
        return copy(targetCells = remaining)
    }
}

/**
 * Finds the next followable step from the current state, in this priority:
 * 1. consistency (a wrong crown or an X mark on a solution cell),
 * 2. local inconsistency (a unit that can never hold a crown),
 * 3. single candidate (a region/row/column with exactly one free, conflict-free cell),
 * 4. single-unit elimination (a region confined to a line, or a line confined to a region),
 * 5. pair elimination (two regions in two lines, or two lines in two regions),
 * 6. fallback (an unsolved cell taken from the unique solution).
 *
 * Returns null when the puzzle is solved or no hint can be derived. A cell still counts as a
 * possible crown position when it is empty and conflicts with no already placed crown.
 */
object HintAnalyzer {

    fun nextHint(game: GameState): Hint? {
        if (game.status != GameStatus.PLAYING) return null
        val board = game.board
        val puzzle = board.puzzle
        val n = puzzle.size
        if (board.isSolved()) return null

        // 1) Global consistency: with a unique solution, a wrong crown or an X on a solution
        // cell makes the board impossible to complete. Never derive patterns from such a board.
        val wrongCrowns = board.queens.filter { !puzzle.isSolutionCell(it) }
        if (wrongCrowns.isNotEmpty()) {
            return Hint(
                HintAction.REMOVE_CROWN,
                HintReason.WRONG_CROWN,
                highlight = emptyList(),
                targetCells = wrongCrowns,
            )
        }
        val wrongMarks = (0 until n).mapNotNull { row ->
            val cell = puzzle.index(row, puzzle.solution[row])
            if (board[cell] == CellState.MARKED_X) cell else null
        }
        if (wrongMarks.isNotEmpty()) {
            return Hint(
                HintAction.REMOVE_X,
                HintReason.WRONG_MARK,
                highlight = emptyList(),
                targetCells = wrongMarks,
            )
        }

        val queens = board.queens
        fun candidate(cell: Int): Boolean =
            board[cell] == CellState.EMPTY && queens.none { RuleChecker.conflict(puzzle, cell, it) }

        val regions = (0 until n).map { r -> (0 until n * n).filter { puzzle.regionAt(it) == r } }
        val rows = (0 until n).map { r -> (0 until n).map { r * n + it } }
        val columns = (0 until n).map { c -> (0 until n).map { it * n + c } }
        fun candidates(cells: List<Int>) = cells.filter(::candidate)
        fun hasQueen(cells: List<Int>) = cells.any { board[it] == CellState.QUEEN }

        val regionCandidates = regions.map { candidates(it) }
        val rowCandidates = rows.map { if (hasQueen(it)) emptyList() else candidates(it) }
        val columnCandidates = columns.map { if (hasQueen(it)) emptyList() else candidates(it) }

        fun unit(kind: HintTarget, index: Int) = HintUnit(kind, index)
        fun free(cells: List<Int>) = cells.filter { board[it] == CellState.EMPTY }

        // 2) Local inconsistency: a unit without a crown and without any possible cell can never be completed.
        val stuck = buildList {
            regions.forEachIndexed { r, cells -> if (!hasQueen(cells) && regionCandidates[r].isEmpty()) add(unit(HintTarget.REGION, r)) }
            rows.forEachIndexed { r, cells -> if (!hasQueen(cells) && rowCandidates[r].isEmpty()) add(unit(HintTarget.ROW, r)) }
            columns.forEachIndexed { c, cells -> if (!hasQueen(cells) && columnCandidates[c].isEmpty()) add(unit(HintTarget.COLUMN, c)) }
        }
        if (stuck.isNotEmpty()) {
            return Hint(HintAction.WARN, HintReason.INCONSISTENT, stuck, targetCells = emptyList())
        }

        // 3) Single candidate: exactly one free, conflict-free cell in a region, row, or column.
        regionCandidates.forEachIndexed { r, cells ->
            if (cells.size == 1) return Hint(HintAction.PLACE_CROWN, HintReason.SINGLE_CANDIDATE, listOf(unit(HintTarget.REGION, r)), targetCells = cells)
        }
        rowCandidates.forEachIndexed { r, cells ->
            if (cells.size == 1) return Hint(HintAction.PLACE_CROWN, HintReason.SINGLE_CANDIDATE, listOf(unit(HintTarget.ROW, r)), targetCells = cells)
        }
        columnCandidates.forEachIndexed { c, cells ->
            if (cells.size == 1) return Hint(HintAction.PLACE_CROWN, HintReason.SINGLE_CANDIDATE, listOf(unit(HintTarget.COLUMN, c)), targetCells = cells)
        }

        // 4) Single-unit elimination: a region confined to a line, or a line confined to a region.
        for (r in 0 until n) {
            val cells = regionCandidates[r]
            if (cells.size < 2) continue
            cells.map { it / n }.distinct().singleOrNull()?.let { row ->
                val targets = free(rows[row]).filter { puzzle.regionAt(it) != r }
                if (targets.isNotEmpty()) {
                    return Hint(HintAction.MARK_X, HintReason.REGION_TO_LINE_ELIMINATION, listOf(unit(HintTarget.REGION, r)), listOf(unit(HintTarget.ROW, row)), targets)
                }
            }
            cells.map { it % n }.distinct().singleOrNull()?.let { column ->
                val targets = free(columns[column]).filter { puzzle.regionAt(it) != r }
                if (targets.isNotEmpty()) {
                    return Hint(HintAction.MARK_X, HintReason.REGION_TO_LINE_ELIMINATION, listOf(unit(HintTarget.REGION, r)), listOf(unit(HintTarget.COLUMN, column)), targets)
                }
            }
        }
        for (r in 0 until n) {
            val cells = rowCandidates[r]
            if (cells.size < 2) continue
            cells.map { puzzle.regionAt(it) }.distinct().singleOrNull()?.let { region ->
                val targets = free(regions[region]).filter { it / n != r }
                if (targets.isNotEmpty()) {
                    return Hint(HintAction.MARK_X, HintReason.LINE_TO_REGION_ELIMINATION, listOf(unit(HintTarget.ROW, r)), listOf(unit(HintTarget.REGION, region)), targets)
                }
            }
        }
        for (c in 0 until n) {
            val cells = columnCandidates[c]
            if (cells.size < 2) continue
            cells.map { puzzle.regionAt(it) }.distinct().singleOrNull()?.let { region ->
                val targets = free(regions[region]).filter { it % n != c }
                if (targets.isNotEmpty()) {
                    return Hint(HintAction.MARK_X, HintReason.LINE_TO_REGION_ELIMINATION, listOf(unit(HintTarget.COLUMN, c)), listOf(unit(HintTarget.REGION, region)), targets)
                }
            }
        }

        // 5) Pair elimination: two regions confined to the same two rows, or the same two columns.
        for (a in 0 until n) for (b in a + 1 until n) {
            if (regionCandidates[a].isEmpty() || regionCandidates[b].isEmpty()) continue
            val rowsA = regionCandidates[a].map { it / n }.toSet()
            val rowsB = regionCandidates[b].map { it / n }.toSet()
            if (rowsA.size == 2 && rowsA == rowsB) {
                val lines = rowsA.sorted()
                val targets = free(rows[lines[0]] + rows[lines[1]]).filter { puzzle.regionAt(it) != a && puzzle.regionAt(it) != b }
                if (targets.isNotEmpty()) {
                    return Hint(HintAction.MARK_X, HintReason.PAIR_REGIONS_TO_LINES_ELIMINATION, listOf(unit(HintTarget.REGION, a), unit(HintTarget.REGION, b)), lines.map { unit(HintTarget.ROW, it) }, targets)
                }
            }
            val colsA = regionCandidates[a].map { it % n }.toSet()
            val colsB = regionCandidates[b].map { it % n }.toSet()
            if (colsA.size == 2 && colsA == colsB) {
                val lines = colsA.sorted()
                val targets = free(columns[lines[0]] + columns[lines[1]]).filter { puzzle.regionAt(it) != a && puzzle.regionAt(it) != b }
                if (targets.isNotEmpty()) {
                    return Hint(HintAction.MARK_X, HintReason.PAIR_REGIONS_TO_LINES_ELIMINATION, listOf(unit(HintTarget.REGION, a), unit(HintTarget.REGION, b)), lines.map { unit(HintTarget.COLUMN, it) }, targets)
                }
            }
        }

        // 5) Pair elimination: two rows confined to the same two regions, or the same for columns.
        for (a in 0 until n) for (b in a + 1 until n) {
            if (rowCandidates[a].isEmpty() || rowCandidates[b].isEmpty()) continue
            val regsA = rowCandidates[a].map { puzzle.regionAt(it) }.toSet()
            val regsB = rowCandidates[b].map { puzzle.regionAt(it) }.toSet()
            if (regsA.size == 2 && regsA == regsB) {
                val groups = regsA.sorted()
                val targets = free(regions[groups[0]] + regions[groups[1]]).filter { it / n != a && it / n != b }
                if (targets.isNotEmpty()) {
                    return Hint(HintAction.MARK_X, HintReason.PAIR_LINES_TO_REGIONS_ELIMINATION, listOf(unit(HintTarget.ROW, a), unit(HintTarget.ROW, b)), groups.map { unit(HintTarget.REGION, it) }, targets)
                }
            }
            if (columnCandidates[a].isEmpty() || columnCandidates[b].isEmpty()) continue
            val regsCa = columnCandidates[a].map { puzzle.regionAt(it) }.toSet()
            val regsCb = columnCandidates[b].map { puzzle.regionAt(it) }.toSet()
            if (regsCa.size == 2 && regsCa == regsCb) {
                val groups = regsCa.sorted()
                val targets = free(regions[groups[0]] + regions[groups[1]]).filter { it % n != a && it % n != b }
                if (targets.isNotEmpty()) {
                    return Hint(HintAction.MARK_X, HintReason.PAIR_LINES_TO_REGIONS_ELIMINATION, listOf(unit(HintTarget.COLUMN, a), unit(HintTarget.COLUMN, b)), groups.map { unit(HintTarget.REGION, it) }, targets)
                }
            }
        }

        // 6) Fallback: reveal an unsolved cell of the unique solution (a spoiler, not a deduction).
        for (r in 0 until n) {
            val cell = puzzle.index(r, puzzle.solution[r])
            if (board[cell] != CellState.QUEEN && candidate(cell)) {
                return Hint(HintAction.PLACE_CROWN, HintReason.SOLUTION_FALLBACK, listOf(unit(HintTarget.REGION, puzzle.regionAt(cell))), targetCells = listOf(cell))
            }
        }
        return null
    }
}
