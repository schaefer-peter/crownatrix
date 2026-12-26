package de.schaefer.crownatrix.engine

enum class GameStatus { PLAYING, WON, LOST }

/** Event returned for UI haptics/feedback. */
enum class GameEvent { MARK, QUEEN, MISTAKE, WON, LOST }

/** Cell [index] previously had state [previous]. */
data class Change(val index: Int, val previous: CellState)

/** An undoable move; may span multiple cells (crown + automatic X marks). */
data class Move(val changes: List<Change>)

/**
 * Rule variants:
 * - [autoX]: automatically mark blocked cells with X when placing a crown without a conflict.
 */
data class Rules(val autoX: Boolean = false)

/**
 * Pure game logic (immutable).
 *
 * Any crown that is not part of the solution is a mistake: it is highlighted in red and immediately
 * costs a heart. Rule conflicts are highlighted in red as well. At most one heart is lost per move,
 * and hearts already lost are never refunded.
 */
data class GameState(
    val board: Board,
    val hearts: Int = MAX_HEARTS,
    val history: List<Move> = emptyList(),
    val status: GameStatus = GameStatus.PLAYING,
) {
    val canUndo get() = status == GameStatus.PLAYING && history.isNotEmpty()

    /** Cells highlighted in red: rule conflicts and crowns that are not part of the solution. */
    fun errorCells(): Set<Int> =
        board.conflicts() + board.queens.filter { !board.puzzle.isSolutionCell(it) }

    /** Simple tap: EMPTY ↔ X; a crown is removed in the process. */
    fun tap(index: Int, rules: Rules = Rules(), now: Long = 0L): GameState = when (board[index]) {
        CellState.EMPTY -> set(index, CellState.MARKED_X, rules)
        CellState.MARKED_X, CellState.QUEEN -> set(index, CellState.EMPTY, rules)
    }

    /** Place or remove a crown. */
    fun toggleQueen(index: Int, rules: Rules = Rules(), now: Long = 0L): GameState =
        set(index, if (board[index] == CellState.QUEEN) CellState.EMPTY else CellState.QUEEN, rules)

    /**
     * Second quick tap on the same cell: reverts the effect of the first tap and toggles
     * the crown. Thus the double tap replaces the first move (one move, one undo step).
     */
    fun doubleTap(index: Int, rules: Rules = Rules(), now: Long = 0L): GameState {
        val firstTapped = history.lastOrNull()?.changes?.firstOrNull()?.index == index
        return (if (firstTapped) undo(rules) else this).toggleQueen(index, rules)
    }

    /** Swipe: marks all empty cells in [indices] with X as a single move. Crowns and existing X marks remain. */
    fun markCells(indices: Collection<Int>, rules: Rules = Rules(), now: Long = 0L): GameState {
        if (status != GameStatus.PLAYING) return this
        val targets = indices.distinct().filter { board[it] == CellState.EMPTY }
        if (targets.isEmpty()) return this
        val newBoard = targets.fold(board) { b, i -> b.with(i, CellState.MARKED_X) }
        val move = Move(targets.map { Change(it, CellState.EMPTY) })
        return track(newBoard, hearts, history + move)
    }

    /** Swipe back over a marked line: removes the X marks in [indices] as a single move. */
    fun clearCells(indices: Collection<Int>, rules: Rules = Rules(), now: Long = 0L): GameState {
        if (status != GameStatus.PLAYING) return this
        val targets = indices.distinct().filter { board[it] == CellState.MARKED_X }
        if (targets.isEmpty()) return this
        val newBoard = targets.fold(board) { b, i -> b.with(i, CellState.EMPTY) }
        val move = Move(targets.map { Change(it, CellState.MARKED_X) })
        return track(newBoard, hearts, history + move)
    }

    /**
     * Free swipe starting on a crown: toggles every touched cell (EMPTY ↔ X) as a single move,
     * so the player can mark or clear the cells around a crown. Crowns are left untouched.
     */
    fun toggleCells(indices: Collection<Int>, rules: Rules = Rules(), now: Long = 0L): GameState {
        if (status != GameStatus.PLAYING) return this
        val targets = indices.distinct().filter { board[it] != CellState.QUEEN }
        if (targets.isEmpty()) return this
        val changes = targets.map { Change(it, board[it]) }
        val newBoard = targets.fold(board) { b, i ->
            b.with(i, if (board[i] == CellState.EMPTY) CellState.MARKED_X else CellState.EMPTY)
        }
        return track(newBoard, hearts, history + Move(changes))
    }

    /** Atomically undoes the last move including all automatically placed X marks. Hearts are not refunded. */
    fun undo(rules: Rules = Rules(), now: Long = 0L): GameState {
        if (!canUndo) return this
        val move = history.last()
        val restored = move.changes.asReversed().fold(board) { b, c -> b.with(c.index, c.previous) }
        return track(restored, hearts, history.dropLast(1))
    }

    /** Event triggered by the transition from [old] to this (null on removal, undo, or no change). */
    fun eventSince(old: GameState): GameEvent? {
        if (this === old) return null
        return when {
            status == GameStatus.WON && old.status != GameStatus.WON -> GameEvent.WON
            status == GameStatus.LOST && old.status != GameStatus.LOST -> GameEvent.LOST
            hearts < old.hearts -> GameEvent.MISTAKE
            !madeMoveSince(old) -> null
            else -> when (board[history.last().changes.first().index]) {
                CellState.QUEEN -> GameEvent.QUEEN
                CellState.MARKED_X -> GameEvent.MARK
                CellState.EMPTY -> null
            }
        }
    }

    private fun madeMoveSince(old: GameState) =
        history.size > old.history.size ||
            (history.size == old.history.size && history.lastOrNull() !== old.history.lastOrNull())

    private fun set(index: Int, state: CellState, rules: Rules): GameState {
        if (status != GameStatus.PLAYING || board[index] == state) return this
        var newBoard = board.with(index, state)
        val changes = arrayListOf(Change(index, board[index]))
        var newHearts = hearts
        if (state == CellState.QUEEN) {
            if (!board.puzzle.isSolutionCell(index)) newHearts--
            if (rules.autoX && index !in newBoard.conflicts()) {
                for (target in blockedCells(board.puzzle, index)) {
                    if (newBoard[target] == CellState.EMPTY) {
                        changes += Change(target, CellState.EMPTY)
                        newBoard = newBoard.with(target, CellState.MARKED_X)
                    }
                }
            }
        }
        return track(newBoard, newHearts, history + Move(changes))
    }

    /** Updates status after a board change. */
    private fun track(newBoard: Board, newHearts: Int, newHistory: List<Move>): GameState {
        val newStatus = when {
            newBoard.isSolved() -> GameStatus.WON
            newHearts <= 0 -> GameStatus.LOST
            else -> GameStatus.PLAYING
        }
        return GameState(newBoard, newHearts, newHistory, newStatus)
    }

    companion object {
        const val MAX_HEARTS = 3

        /** All cells blocked by a crown on [index]: row, column, region, and the 8 neighbors. */
        fun blockedCells(puzzle: Puzzle, index: Int): List<Int> =
            (0 until puzzle.size * puzzle.size).filter { it != index && RuleChecker.conflict(puzzle, index, it) }
    }
}
