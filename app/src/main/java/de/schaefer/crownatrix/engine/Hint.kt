package de.schaefer.crownatrix.engine

import kotlin.math.abs

/** What the player should do with the cells a [Hint] points at. */
enum class HintAction { PLACE_CROWN, MARK_X, REMOVE_CROWN, REMOVE_X, WARN }

/** The kind of unit a hint refers to. */
enum class HintTarget { REGION, ROW, COLUMN }

/** Optional preference for which kind of hint should be preferred when several are available. */
enum class HintPreference { BALANCED, CROWNS_FIRST, MARKS_FIRST }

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

    /** Two rows are confined to the same two columns (or vice versa). */
    PAIR_LINES_TO_LINES_ELIMINATION,

    /** Three regions are all confined to the same three rows (or columns). */
    TRIPLE_REGIONS_TO_LINES_ELIMINATION,

    /** Three rows (or columns) are all confined to the same three regions. */
    TRIPLE_LINES_TO_REGIONS_ELIMINATION,

    /** Three rows are confined to the same three columns (or vice versa). */
    TRIPLE_LINES_TO_LINES_ELIMINATION,

    /** A crown on this cell would leave a region, row, or column without any candidate. */
    BLOCKING_ELIMINATION,

    /** Assuming a crown on this cell leads to an unsolvable board. */
    CONTRADICTION_ELIMINATION,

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
    /** Correction hints are free: they never cost a hint token. */
    val isFree: Boolean
        get() = action == HintAction.WARN || action == HintAction.REMOVE_CROWN || action == HintAction.REMOVE_X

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
 * 5. pair and triple elimination (groups of regions/lines confined to lines/regions),
 * 6. blocking elimination (a crown that would block every candidate of another unit),
 * 7. contradiction elimination (assuming a crown makes the board unsolvable),
 * 8. fallback (an unsolved cell taken from the unique solution).
 *
 * Every returned hint is validated against the unique solution, so it can never contradict it.
 * Among equally strong patterns the one with the fewest target cells and the closest connection
 * to existing marks is preferred.
 *
 * Returns null when the puzzle is solved or no hint can be derived. A cell still counts as a
 * possible crown position when it is empty and conflicts with no already placed crown.
 */
object HintAnalyzer {

    fun nextHint(game: GameState, preference: HintPreference = HintPreference.BALANCED): Hint? {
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
        // Solver-backed safety net for any other contradictory board state.
        if (!Solver.hasSolution(board)) {
            return Hint(HintAction.WARN, HintReason.INCONSISTENT, highlight = emptyList(), targetCells = emptyList())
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

        val hints = ArrayList<Hint>()

        /** Adds [hint] only if its targets are valid for the current board and the unique solution. */
        fun offer(hint: Hint) {
            val valid = when (hint.action) {
                HintAction.PLACE_CROWN -> hint.targetCells.size == 1 &&
                    hint.targetCells.all { candidate(it) && puzzle.isSolutionCell(it) }
                HintAction.MARK_X -> hint.targetCells.isNotEmpty() &&
                    hint.targetCells.all { board[it] == CellState.EMPTY && !puzzle.isSolutionCell(it) }
                HintAction.REMOVE_CROWN -> hint.targetCells.isNotEmpty() &&
                    hint.targetCells.all { board[it] == CellState.QUEEN && !puzzle.isSolutionCell(it) }
                HintAction.REMOVE_X -> hint.targetCells.isNotEmpty() &&
                    hint.targetCells.all { board[it] == CellState.MARKED_X && puzzle.isSolutionCell(it) }
                HintAction.WARN -> true
            }
            if (valid) hints += hint
        }

        // 3) Single candidate: exactly one free, conflict-free cell in a region, row, or column.
        regionCandidates.forEachIndexed { r, cells ->
            if (cells.size == 1) offer(Hint(HintAction.PLACE_CROWN, HintReason.SINGLE_CANDIDATE, listOf(unit(HintTarget.REGION, r)), targetCells = cells))
        }
        rowCandidates.forEachIndexed { r, cells ->
            if (cells.size == 1) offer(Hint(HintAction.PLACE_CROWN, HintReason.SINGLE_CANDIDATE, listOf(unit(HintTarget.ROW, r)), targetCells = cells))
        }
        columnCandidates.forEachIndexed { c, cells ->
            if (cells.size == 1) offer(Hint(HintAction.PLACE_CROWN, HintReason.SINGLE_CANDIDATE, listOf(unit(HintTarget.COLUMN, c)), targetCells = cells))
        }

        // 4) Single-unit elimination: a region confined to a line, or a line confined to a region.
        for (r in 0 until n) {
            val cells = regionCandidates[r]
            if (cells.size < 2) continue
            cells.map { it / n }.distinct().singleOrNull()?.let { row ->
                val targets = free(rows[row]).filter { puzzle.regionAt(it) != r }
                if (targets.isNotEmpty()) {
                    offer(Hint(HintAction.MARK_X, HintReason.REGION_TO_LINE_ELIMINATION, listOf(unit(HintTarget.REGION, r)), listOf(unit(HintTarget.ROW, row)), targets))
                }
            }
            cells.map { it % n }.distinct().singleOrNull()?.let { column ->
                val targets = free(columns[column]).filter { puzzle.regionAt(it) != r }
                if (targets.isNotEmpty()) {
                    offer(Hint(HintAction.MARK_X, HintReason.REGION_TO_LINE_ELIMINATION, listOf(unit(HintTarget.REGION, r)), listOf(unit(HintTarget.COLUMN, column)), targets))
                }
            }
        }
        for (r in 0 until n) {
            val cells = rowCandidates[r]
            if (cells.size < 2) continue
            cells.map { puzzle.regionAt(it) }.distinct().singleOrNull()?.let { region ->
                val targets = free(regions[region]).filter { it / n != r }
                if (targets.isNotEmpty()) {
                    offer(Hint(HintAction.MARK_X, HintReason.LINE_TO_REGION_ELIMINATION, listOf(unit(HintTarget.ROW, r)), listOf(unit(HintTarget.REGION, region)), targets))
                }
            }
        }
        for (c in 0 until n) {
            val cells = columnCandidates[c]
            if (cells.size < 2) continue
            cells.map { puzzle.regionAt(it) }.distinct().singleOrNull()?.let { region ->
                val targets = free(regions[region]).filter { it % n != c }
                if (targets.isNotEmpty()) {
                    offer(Hint(HintAction.MARK_X, HintReason.LINE_TO_REGION_ELIMINATION, listOf(unit(HintTarget.COLUMN, c)), listOf(unit(HintTarget.REGION, region)), targets))
                }
            }
        }

        // 5) Pair and triple elimination. If k regions only have candidates in k lines (or vice
        // versa), those k regions consume all k lines, so every other region is eliminated there.
        val groupsBySize = (2..3).associateWith { k -> combinations(n, k) }
        for (k in 2..3) for (group in groupsBySize.getValue(k)) {
            val groupRegions = group.toSet()
            val regionLists = group.map { regionCandidates[it] }
            if (regionLists.any { it.isEmpty() }) continue

            val rowSets = regionLists.map { cells -> cells.map { it / n }.toSet() }
            val rowUnion = rowSets.reduce { acc, set -> acc + set }
            if (rowUnion.size == k) {
                val targets = free(rowUnion.sorted().flatMap { rows[it] })
                    .filter { puzzle.regionAt(it) !in groupRegions }
                if (targets.isNotEmpty()) {
                    val reason = if (k == 2) HintReason.PAIR_REGIONS_TO_LINES_ELIMINATION
                    else HintReason.TRIPLE_REGIONS_TO_LINES_ELIMINATION
                    offer(Hint(HintAction.MARK_X, reason, group.map { unit(HintTarget.REGION, it) }, rowUnion.sorted().map { unit(HintTarget.ROW, it) }, targets))
                }
            }

            val colSets = regionLists.map { cells -> cells.map { it % n }.toSet() }
            val colUnion = colSets.reduce { acc, set -> acc + set }
            if (colUnion.size == k) {
                val targets = free(colUnion.sorted().flatMap { columns[it] })
                    .filter { puzzle.regionAt(it) !in groupRegions }
                if (targets.isNotEmpty()) {
                    val reason = if (k == 2) HintReason.PAIR_REGIONS_TO_LINES_ELIMINATION
                    else HintReason.TRIPLE_REGIONS_TO_LINES_ELIMINATION
                    offer(Hint(HintAction.MARK_X, reason, group.map { unit(HintTarget.REGION, it) }, colUnion.sorted().map { unit(HintTarget.COLUMN, it) }, targets))
                }
            }
        }
        for (k in 2..3) for (group in groupsBySize.getValue(k)) {
            val groupRows = group.toSet()
            val rowLists = group.map { rowCandidates[it] }
            if (rowLists.none { it.isEmpty() }) {
                val regionSets = rowLists.map { cells -> cells.map { puzzle.regionAt(it) }.toSet() }
                val regionUnion = regionSets.reduce { acc, set -> acc + set }
                if (regionUnion.size == k) {
                    val targets = free(regionUnion.sorted().flatMap { regions[it] }).filter { it / n !in groupRows }
                    if (targets.isNotEmpty()) {
                        val reason = if (k == 2) HintReason.PAIR_LINES_TO_REGIONS_ELIMINATION
                        else HintReason.TRIPLE_LINES_TO_REGIONS_ELIMINATION
                        offer(Hint(HintAction.MARK_X, reason, group.map { unit(HintTarget.ROW, it) }, regionUnion.sorted().map { unit(HintTarget.REGION, it) }, targets))
                    }
                }

                val columnSets = rowLists.map { cells -> cells.map { it % n }.toSet() }
                val columnUnion = columnSets.reduce { acc, set -> acc + set }
                if (columnUnion.size == k) {
                    val targets = free(columnUnion.sorted().flatMap { columns[it] }).filter { it / n !in groupRows }
                    if (targets.isNotEmpty()) {
                        val reason = if (k == 2) HintReason.PAIR_LINES_TO_LINES_ELIMINATION
                        else HintReason.TRIPLE_LINES_TO_LINES_ELIMINATION
                        offer(Hint(HintAction.MARK_X, reason, group.map { unit(HintTarget.ROW, it) }, columnUnion.sorted().map { unit(HintTarget.COLUMN, it) }, targets))
                    }
                }
            }

            val groupColumns = group.toSet()
            val colLists = group.map { columnCandidates[it] }
            if (colLists.none { it.isEmpty() }) {
                val regionSets = colLists.map { cells -> cells.map { puzzle.regionAt(it) }.toSet() }
                val regionUnion = regionSets.reduce { acc, set -> acc + set }
                if (regionUnion.size == k) {
                    val targets = free(regionUnion.sorted().flatMap { regions[it] }).filter { it % n !in groupColumns }
                    if (targets.isNotEmpty()) {
                        val reason = if (k == 2) HintReason.PAIR_LINES_TO_REGIONS_ELIMINATION
                        else HintReason.TRIPLE_LINES_TO_REGIONS_ELIMINATION
                        offer(Hint(HintAction.MARK_X, reason, group.map { unit(HintTarget.COLUMN, it) }, regionUnion.sorted().map { unit(HintTarget.REGION, it) }, targets))
                    }
                }

                val rowSets = colLists.map { cells -> cells.map { it / n }.toSet() }
                val rowUnion = rowSets.reduce { acc, set -> acc + set }
                if (rowUnion.size == k) {
                    val targets = free(rowUnion.sorted().flatMap { rows[it] }).filter { it % n !in groupColumns }
                    if (targets.isNotEmpty()) {
                        val reason = if (k == 2) HintReason.PAIR_LINES_TO_LINES_ELIMINATION
                        else HintReason.TRIPLE_LINES_TO_LINES_ELIMINATION
                        offer(Hint(HintAction.MARK_X, reason, group.map { unit(HintTarget.COLUMN, it) }, rowUnion.sorted().map { unit(HintTarget.ROW, it) }, targets))
                    }
                }
            }
        }

        // 6) Neighborhood / blocking rule: if a crown on c would leave a unit without any
        // candidate (because all its candidates conflict with c, including diagonal touching),
        // c can never hold a crown.
        fun checkBlocking(unitCells: List<Int>, unitsCandidates: List<Int>, hintUnit: HintUnit) {
            if (unitsCandidates.isEmpty()) return
            val unitCellSet = unitCells.toSet()
            for (c in 0 until n * n) {
                if (c in unitCellSet || !candidate(c)) continue
                if (unitsCandidates.all { RuleChecker.conflict(puzzle, c, it) }) {
                    offer(Hint(HintAction.MARK_X, HintReason.BLOCKING_ELIMINATION, listOf(hintUnit), targetCells = listOf(c)))
                }
            }
        }
        for (r in 0 until n) {
            if (!hasQueen(regions[r])) checkBlocking(regions[r], regionCandidates[r], unit(HintTarget.REGION, r))
            if (!hasQueen(rows[r])) checkBlocking(rows[r], rowCandidates[r], unit(HintTarget.ROW, r))
            if (!hasQueen(columns[r])) checkBlocking(columns[r], columnCandidates[r], unit(HintTarget.COLUMN, r))
        }

        if (hints.isNotEmpty()) {
            val comparator = compareBy<Hint> { reasonRank(it.reason) }
                .thenBy { it.targetCells.size }
                .thenByDescending { anchorScore(it, board, n) }
            val chosen = when (preference) {
                HintPreference.CROWNS_FIRST ->
                    hints.filter { it.action == HintAction.PLACE_CROWN }.minWithOrNull(comparator)
                        ?: hints.minWithOrNull(comparator)
                HintPreference.MARKS_FIRST ->
                    hints.filter { it.action == HintAction.MARK_X }.minWithOrNull(comparator)
                        ?: hints.minWithOrNull(comparator)
                HintPreference.BALANCED -> hints.minWithOrNull(comparator)
            }
            return chosen
        }

        // 7) Contradiction elimination: assume a crown at a candidate cell and propagate forced
        // crowns. If that reaches a contradiction (or the solver finds no completion), the
        // assumption is impossible and the cell can be marked with X instead of revealing a
        // solution crown directly.
        val cellOrder = (0 until n * n).filter { candidate(it) }
        for (c in cellOrder) {
            if (puzzle.isSolutionCell(c)) continue
            val cause = contradictionUnit(board, c)
            if (cause != null) {
                return Hint(
                    HintAction.MARK_X,
                    HintReason.CONTRADICTION_ELIMINATION,
                    highlight = listOf(cause),
                    targetCells = listOf(c),
                )
            }
        }
        for (c in cellOrder) {
            if (puzzle.isSolutionCell(c)) continue
            if (Solver.solutions(board.with(c, CellState.QUEEN), 1).isEmpty()) {
                return Hint(
                    HintAction.MARK_X,
                    HintReason.CONTRADICTION_ELIMINATION,
                    highlight = emptyList(),
                    targetCells = listOf(c),
                )
            }
        }

        // 8) Fallback: reveal an unsolved cell of the unique solution (a spoiler, not a deduction).
        for (r in 0 until n) {
            val cell = puzzle.index(r, puzzle.solution[r])
            if (board[cell] != CellState.QUEEN && candidate(cell)) {
                return Hint(
                    HintAction.PLACE_CROWN,
                    HintReason.SOLUTION_FALLBACK,
                    listOf(unit(HintTarget.REGION, puzzle.regionAt(cell))),
                    targetCells = listOf(cell),
                )
            }
        }
        return null
    }

    /**
     * Places a hypothetical crown on [cell] and repeatedly places forced single candidates.
     * Returns the unit that gets stuck, or null if no contradiction is found this way.
     */
    private fun contradictionUnit(board: Board, cell: Int): HintUnit? {
        val puzzle = board.puzzle
        val n = puzzle.size
        val regions = (0 until n).map { r -> (0 until n * n).filter { puzzle.regionAt(it) == r } }
        val rows = (0 until n).map { r -> (0 until n).map { r * n + it } }
        val columns = (0 until n).map { c -> (0 until n).map { it * n + c } }
        var current = board.with(cell, CellState.QUEEN)
        repeat(n * n + 1) {
            val queens = current.queens
            fun possible(cells: List<Int>) = cells.filter { c ->
                current[c] == CellState.EMPTY && queens.none { RuleChecker.conflict(puzzle, c, it) }
            }
            fun hasQueen(cells: List<Int>) = cells.any { current[it] == CellState.QUEEN }

            var forced: Pair<Int, Int>? = null
            for (kind in HintTarget.entries) {
                val units = when (kind) {
                    HintTarget.REGION -> regions
                    HintTarget.ROW -> rows
                    HintTarget.COLUMN -> columns
                }
                units.forEachIndexed { index, cells ->
                    if (hasQueen(cells)) return@forEachIndexed
                    val cand = possible(cells)
                    if (cand.isEmpty()) return HintUnit(kind, index)
                    if (cand.size == 1 && forced == null) forced = cand.first() to index
                }
            }
            val next = forced?.first ?: return null
            current = current.with(next, CellState.QUEEN)
        }
        return null
    }

    /** Number of target cells touching an existing mark or crown (diagonal included). */
    private fun anchorScore(hint: Hint, board: Board, n: Int): Int {
        val marks = board.cells.indices.filter {
            board[it] == CellState.MARKED_X || board[it] == CellState.QUEEN
        }
        if (marks.isEmpty()) return 0
        return hint.targetCells.count { target ->
            val tr = target / n
            val tc = target % n
            marks.any { mark ->
                abs(tr - mark / n) <= 1 && abs(tc - mark % n) <= 1 && mark != target
            }
        }
    }

    private fun reasonRank(reason: HintReason): Int = when (reason) {
        HintReason.SINGLE_CANDIDATE -> 0
        HintReason.REGION_TO_LINE_ELIMINATION, HintReason.LINE_TO_REGION_ELIMINATION -> 1
        HintReason.PAIR_REGIONS_TO_LINES_ELIMINATION,
        HintReason.PAIR_LINES_TO_REGIONS_ELIMINATION,
        HintReason.PAIR_LINES_TO_LINES_ELIMINATION -> 2
        HintReason.TRIPLE_REGIONS_TO_LINES_ELIMINATION,
        HintReason.TRIPLE_LINES_TO_REGIONS_ELIMINATION,
        HintReason.TRIPLE_LINES_TO_LINES_ELIMINATION -> 3
        HintReason.BLOCKING_ELIMINATION -> 4
        HintReason.CONTRADICTION_ELIMINATION -> 5
        HintReason.WRONG_CROWN, HintReason.WRONG_MARK, HintReason.INCONSISTENT -> 6
        HintReason.SOLUTION_FALLBACK -> 7
    }

    private fun combinations(n: Int, k: Int): List<List<Int>> {
        val result = ArrayList<List<Int>>()
        fun collect(start: Int, current: MutableList<Int>) {
            if (current.size == k) {
                result += current.toList()
                return
            }
            val remaining = k - current.size
            for (i in start..n - remaining) {
                current += i
                collect(i + 1, current)
                current.removeAt(current.lastIndex)
            }
        }
        collect(0, ArrayList(k))
        return result
    }
}
