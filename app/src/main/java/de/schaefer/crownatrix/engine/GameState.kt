package de.schaefer.crownatrix.engine

enum class GameStatus { PLAYING, WON, LOST }

/** Event returned for UI haptics/feedback. */
enum class GameEvent { MARK, QUEEN, CONFLICT, MISTAKE, WON, LOST }

/** Cell [index] previously had state [previous]. */
data class Change(val index: Int, val previous: CellState)

/** An undoable move; may span multiple cells (crown + automatic X marks). */
data class Move(val changes: List<Change>)

/** Two conflicting crowns (cell indices, smaller one first). */
typealias ConflictPair = Pair<Int, Int>

/**
 * Rule variants:
 * - [autoX]: automatically mark blocked cells with X when placing a crown without a conflict.
 * - [strict]: immediate heart loss for any crown that is not part of the solution
 *   (off = fair: only rule conflicts cost a heart).
 */
data class Rules(val autoX: Boolean = false, val strict: Boolean = false)

/**
 * Pure game logic (immutable), driven by explicit timestamps [now] in milliseconds.
 *
 * Fair mode: A newly created rule conflict is marked immediately but only costs a heart after the
 * grace period [GRACE_MS] ([settleConflicts]) — and only if it still exists then. Moving the crown
 * in time or undoing the move costs nothing. Hearts already lost are never refunded.
 * At most one heart is lost per move, even if several conflicts arise.
 */
data class GameState(
    val board: Board,
    val hearts: Int = MAX_HEARTS,
    val history: List<Move> = emptyList(),
    val status: GameStatus = GameStatus.PLAYING,
    /** Conflicts that have already been paid for (or no longer need to be paid). */
    val charged: Set<ConflictPair> = emptySet(),
    /** New conflicts within the grace period, each with its creation time. */
    val pending: Map<ConflictPair, Long> = emptyMap(),
) {
    val canUndo get() = status == GameStatus.PLAYING && history.isNotEmpty()

    /** Cells highlighted in red: rule conflicts; in strict mode also crowns that are not part of the solution. */
    fun errorCells(strict: Boolean = false): Set<Int> =
        if (strict) board.conflicts() + board.queens.filter { !board.puzzle.isSolutionCell(it) } else board.conflicts()

    /** Simple tap: EMPTY ↔ X; a crown is removed in the process. */
    fun tap(index: Int, rules: Rules = Rules(), now: Long = 0L): GameState = when (board[index]) {
        CellState.EMPTY -> set(index, CellState.MARKED_X, rules, now)
        CellState.MARKED_X, CellState.QUEEN -> set(index, CellState.EMPTY, rules, now)
    }

    /** Place or remove a crown. */
    fun toggleQueen(index: Int, rules: Rules = Rules(), now: Long = 0L): GameState =
        set(index, if (board[index] == CellState.QUEEN) CellState.EMPTY else CellState.QUEEN, rules, now)

    /**
     * Second quick tap on the same cell: reverts the effect of the first tap and toggles
     * the crown. Thus the double tap replaces the first move (one move, one undo step).
     */
    fun doubleTap(index: Int, rules: Rules = Rules(), now: Long = 0L): GameState {
        val firstTapped = history.lastOrNull()?.changes?.firstOrNull()?.index == index
        return (if (firstTapped) undo(rules, now) else this).toggleQueen(index, rules, now)
    }

    /** Swipe: marks all empty cells in [indices] with X as a single move. Crowns and existing X marks remain. */
    fun markCells(indices: Collection<Int>, rules: Rules = Rules(), now: Long = 0L): GameState {
        if (status != GameStatus.PLAYING) return this
        val targets = indices.distinct().filter { board[it] == CellState.EMPTY }
        if (targets.isEmpty()) return this
        val newBoard = targets.fold(board) { b, i -> b.with(i, CellState.MARKED_X) }
        val move = Move(targets.map { Change(it, CellState.EMPTY) })
        return track(newBoard, hearts, history + move, rules.strict, now)
    }

    /** Swipe back over a marked line: removes the X marks in [indices] as a single move. */
    fun clearCells(indices: Collection<Int>, rules: Rules = Rules(), now: Long = 0L): GameState {
        if (status != GameStatus.PLAYING) return this
        val targets = indices.distinct().filter { board[it] == CellState.MARKED_X }
        if (targets.isEmpty()) return this
        val newBoard = targets.fold(board) { b, i -> b.with(i, CellState.EMPTY) }
        val move = Move(targets.map { Change(it, CellState.MARKED_X) })
        return track(newBoard, hearts, history + move, rules.strict, now)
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
        return track(newBoard, hearts, history + Move(changes), rules.strict, now)
    }

    /** Atomically undoes the last move including all automatically placed X marks. Hearts are not refunded. */
    fun undo(rules: Rules = Rules(), now: Long = 0L): GameState {
        if (!canUndo) return this
        val move = history.last()
        val restored = move.changes.asReversed().fold(board) { b, c -> b.with(c.index, c.previous) }
        return track(restored, hearts, history.dropLast(1), rules.strict, now)
    }

    /** After the grace period, deducts a heart per responsible move for new conflicts that still exist. */
    fun settleConflicts(now: Long): GameState {
        if (status != GameStatus.PLAYING || pending.isEmpty()) return this
        val expired = pending.filter { now - it.value >= GRACE_MS }
        if (expired.isEmpty()) return this
        val newHearts = (hearts - expired.values.distinct().size).coerceAtLeast(0)
        return copy(
            hearts = newHearts,
            status = if (newHearts <= 0) GameStatus.LOST else GameStatus.PLAYING,
            charged = charged + expired.keys,
            pending = pending - expired.keys,
        )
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
                CellState.QUEEN ->
                    if ((pending.keys - old.pending.keys).isNotEmpty()) GameEvent.CONFLICT else GameEvent.QUEEN
                CellState.MARKED_X -> GameEvent.MARK
                CellState.EMPTY -> null
            }
        }
    }

    private fun madeMoveSince(old: GameState) =
        history.size > old.history.size ||
            (history.size == old.history.size && history.lastOrNull() !== old.history.lastOrNull())

    private fun set(index: Int, state: CellState, rules: Rules, now: Long): GameState {
        if (status != GameStatus.PLAYING || board[index] == state) return this
        var newBoard = board.with(index, state)
        val changes = arrayListOf(Change(index, board[index]))
        var newHearts = hearts
        if (state == CellState.QUEEN) {
            val deviates = !board.puzzle.isSolutionCell(index)
            if (rules.strict && deviates) newHearts--
            if (rules.autoX && index !in newBoard.conflicts()) {
                for (target in blockedCells(board.puzzle, index)) {
                    if (newBoard[target] == CellState.EMPTY) {
                        changes += Change(target, CellState.EMPTY)
                        newBoard = newBoard.with(target, CellState.MARKED_X)
                    }
                }
            }
        }
        return track(newBoard, newHearts, history + Move(changes), rules.strict, now)
    }

    /** Updates conflict accounting and status after a board change. */
    private fun track(newBoard: Board, newHearts: Int, newHistory: List<Move>, strict: Boolean, now: Long): GameState {
        val current = newBoard.conflictPairs()
        var newCharged = charged.filterTo(HashSet()) { it in current }
        val newPending = pending.filterKeys { it in current }.toMutableMap()
        val fresh = current.filter { it !in newCharged && it !in newPending }
        // Strict: deviation is penalized immediately on placement; follow-up conflicts cost nothing extra.
        if (strict) newCharged += fresh else fresh.forEach { newPending[it] = now }
        val newStatus = when {
            newBoard.isSolved() -> GameStatus.WON
            newHearts <= 0 -> GameStatus.LOST
            else -> GameStatus.PLAYING
        }
        return GameState(newBoard, newHearts, newHistory, newStatus, newCharged, newPending)
    }

    companion object {
        const val MAX_HEARTS = 3
        const val GRACE_MS = 1500L

        /** All cells blocked by a crown on [index]: row, column, region, and the 8 neighbors. */
        fun blockedCells(puzzle: Puzzle, index: Int): List<Int> =
            (0 until puzzle.size * puzzle.size).filter { it != index && RuleChecker.conflict(puzzle, index, it) }
    }
}
