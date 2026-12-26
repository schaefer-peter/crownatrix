package de.schaefer.crownatrix.engine

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameStateTest {
    private val puzzle = PuzzleGenerator(Random(11)).generate(8)
    private val rules = Rules()
    private val autoX = Rules(autoX = true)

    private fun start() = GameState(Board(puzzle))
    private fun solutionCell(row: Int) = puzzle.index(row, puzzle.solution[row])

    /** A cell that is not part of the solution and does not touch/share a crown in rows 0..[rows). */
    private fun harmlessWrongCell(): Int = (0 until 64).first { cell ->
        !puzzle.isSolutionCell(cell) &&
            start().toggleQueen(cell).board.conflicts().isEmpty()
    }

    /** Wrong cell that conflicts with the solution crown in [row] (same row, different column). */
    private fun conflictingCellFor(row: Int): Int {
        val col = (0 until 8).first { it != puzzle.solution[row] }
        return puzzle.index(row, col)
    }

    // --- Conflict detection -------------------------------------------------------------------

    @Test
    fun detectsAllConflictKinds() {
        val a = solutionCell(0)
        val sameRow = puzzle.index(0, (0 until 8).first { it != puzzle.solution[0] })
        val sameCol = puzzle.index((1 until 8).first { r -> r > 1 }, puzzle.solution[0])
        val diagonal = puzzle.index(1, puzzle.solution[0] + if (puzzle.solution[0] < 7) 1 else -1)
        // Same region without row/column/adjacency relation (if the region has such a cell)
        val sameRegion = (0 until 64).firstOrNull { c ->
            c / 8 > 1 && c % 8 != puzzle.solution[0] && puzzle.regionAt(c) == puzzle.regionAt(a)
        }
        for (other in listOfNotNull(sameRow, sameCol, diagonal, sameRegion)) {
            val board = Board(puzzle).with(a, CellState.QUEEN).with(other, CellState.QUEEN)
            assertEquals("cell $other", setOf(minOf(a, other) to maxOf(a, other)), board.conflictPairs())
            assertEquals(setOf(a, other), board.conflicts())
        }
    }

    @Test
    fun solutionPlacementsNeverConflict() {
        var board = Board(puzzle)
        for (row in 0 until 8) board = board.with(solutionCell(row), CellState.QUEEN)
        assertTrue(board.conflictPairs().isEmpty())
    }

    @Test
    fun wrongCrownsAndConflictsAreHighlighted() {
        val wrong = harmlessWrongCell()
        val wrongGame = start().toggleQueen(wrong, rules, 0)
        assertEquals(setOf(wrong), wrongGame.errorCells())

        val conflictGame = start().toggleQueen(solutionCell(0), rules, 0).toggleQueen(conflictingCellFor(0), rules, 100)
        assertEquals(setOf(solutionCell(0), conflictingCellFor(0)), conflictGame.errorCells())
    }

    // --- Mistakes ------------------------------------------------------------------------------

    @Test
    fun wrongCrownIsImmediatelyAnError() {
        val wrong = harmlessWrongCell()
        val game = start().toggleQueen(wrong, rules, 0)
        assertEquals(GameState.MAX_HEARTS - 1, game.hearts)
        assertTrue(wrong in game.errorCells())
        assertEquals(GameEvent.MISTAKE, game.eventSince(start()))
        assertEquals(GameStatus.PLAYING, game.status)
    }

    @Test
    fun wrongCrownDoesNotChargeTwiceForTheFollowUpConflict() {
        val bad = conflictingCellFor(0)
        val game = start().toggleQueen(solutionCell(0), rules, 0).toggleQueen(bad, rules, 10)
        assertEquals(GameState.MAX_HEARTS - 1, game.hearts)
    }

    @Test
    fun solutionPlacementsCostNoHeartsAndWinTheGame() {
        var game = start()
        for (row in 0 until 8) game = game.toggleQueen(solutionCell(row), rules, 0)
        assertEquals(GameStatus.WON, game.status)
        assertEquals(GameState.MAX_HEARTS, game.hearts)
        assertTrue(game.errorCells().isEmpty())
    }

    @Test
    fun removingWrongCrownDoesNotRefundAndReplacingCostsAgain() {
        val wrong = harmlessWrongCell()
        val placed = start().toggleQueen(wrong, rules, 0)
        val removed = placed.toggleQueen(wrong, rules, 10)
        assertEquals(CellState.EMPTY, removed.board[wrong])
        assertEquals(GameState.MAX_HEARTS - 1, removed.hearts)
        val again = removed.toggleQueen(wrong, rules, 20)
        assertEquals(GameState.MAX_HEARTS - 2, again.hearts)
    }

    @Test
    fun threeMistakesEndTheGame() {
        val wrong = harmlessWrongCell()
        var game = start()
        repeat(GameState.MAX_HEARTS) { i ->
            game = game.toggleQueen(wrong, rules, i * 10L)
            if (i < GameState.MAX_HEARTS - 1) game = game.toggleQueen(wrong, rules, i * 10L + 5)
        }
        assertEquals(0, game.hearts)
        assertEquals(GameStatus.LOST, game.status)
        assertEquals(game, game.tap(0, rules, 1000))
    }

    // --- Undo ----------------------------------------------------------------------------------

    @Test
    fun undoIsAtomicForQueenAndAutoX() {
        val cell = solutionCell(3)
        val game = start().toggleQueen(cell, autoX, 0)
        val blocked = GameState.blockedCells(puzzle, cell)
        assertTrue(blocked.isNotEmpty())
        assertTrue(blocked.all { game.board[it] == CellState.MARKED_X })
        assertEquals(1, game.history.size)

        val undone = game.undo(autoX, 10)
        assertTrue(undone.board.cells.all { it == CellState.EMPTY })
        assertTrue(undone.history.isEmpty())
    }

    @Test
    fun undoNeverRefundsHearts() {
        val wrong = harmlessWrongCell()
        val placed = start().toggleQueen(wrong, rules, 0)
        assertEquals(GameState.MAX_HEARTS - 1, placed.hearts)
        val undone = placed.undo(rules, 5)
        assertEquals(CellState.EMPTY, undone.board[wrong])
        assertEquals(GameState.MAX_HEARTS - 1, undone.hearts)
        assertEquals(GameState.MAX_HEARTS - 1, undone.undo(rules, 6).hearts)
    }

    @Test
    fun undoRestoringWrongCrownDoesNotCostAnotherHeart() {
        val wrong = harmlessWrongCell()
        val placed = start().toggleQueen(wrong, rules, 0)
        val removed = placed.toggleQueen(wrong, rules, 10)
        val restored = removed.undo(rules, 20)
        assertEquals(CellState.QUEEN, restored.board[wrong])
        assertEquals(GameState.MAX_HEARTS - 1, restored.hearts)
    }

    // --- Events / game end ---------------------------------------------------------------------

    @Test
    fun eventsReflectTransitions() {
        val s0 = start()
        val x = s0.tap(0, rules, 0)
        assertEquals(GameEvent.MARK, x.eventSince(s0))
        assertNull(x.tap(0, rules, 0).eventSince(x))
        val good = s0.toggleQueen(solutionCell(0), rules, 0)
        assertEquals(GameEvent.QUEEN, good.eventSince(s0))
        assertNull(good.undo(rules, 0).eventSince(good))
        val wrong = s0.toggleQueen(harmlessWrongCell(), rules, 0)
        assertEquals(GameEvent.MISTAKE, wrong.eventSince(s0))

        var game = s0
        for (row in 0 until 7) game = game.toggleQueen(solutionCell(row), rules, 0)
        val last = game.toggleQueen(solutionCell(7), rules, 0)
        assertEquals(GameEvent.WON, last.eventSince(game))
        assertNull(s0.eventSince(s0))
    }

    @Test
    fun autoXCanCompleteThePuzzleAndNoInputAfterwards() {
        var game = start()
        for (row in 0 until 8) game = game.toggleQueen(solutionCell(row), autoX, 0)
        assertEquals(GameStatus.WON, game.status)
        assertEquals(game, game.tap(0, autoX, 0))
        assertEquals(game, game.undo(autoX, 0))
    }

    @Test
    fun autoXStillMarksBlockedCellsAroundWrongCrown() {
        val wrong = harmlessWrongCell()
        val game = start().toggleQueen(wrong, autoX, 0)
        assertTrue(GameState.blockedCells(puzzle, wrong).all { game.board[it] == CellState.MARKED_X })
        assertEquals(GameState.MAX_HEARTS - 1, game.hearts)
        assertTrue(wrong in game.errorCells())
    }

    // --- Double tap and swipe ------------------------------------------------------------------

    @Test
    fun doubleTapReplacesFirstTapWithQueenAndUndoesInOneStep() {
        val cell = solutionCell(2)
        val first = start().tap(cell, rules, 0)
        assertEquals(CellState.MARKED_X, first.board[cell])
        val game = first.doubleTap(cell, rules, 100)
        assertEquals(CellState.QUEEN, game.board[cell])
        assertEquals(1, game.history.size)
        assertEquals(GameEvent.QUEEN, game.eventSince(first))
        assertTrue(game.undo(rules, 200).board.cells.all { it == CellState.EMPTY })
    }

    @Test
    fun doubleTapOnMarkedCellAndOnQueen() {
        val cell = solutionCell(2)
        val marked = start().tap(cell, rules, 0)
        // Cell was already X: first tap -> empty, second -> crown (original X state is preserved by undo)
        val game = marked.tap(cell, rules, 10).doubleTap(cell, rules, 20)
        assertEquals(CellState.QUEEN, game.board[cell])
        assertEquals(CellState.MARKED_X, game.undo(rules, 30).board[cell])
        // Double tap on a crown removes it again (like a simple toggle)
        val queen = start().toggleQueen(cell, rules, 0)
        assertEquals(CellState.EMPTY, queen.tap(cell, rules, 10).doubleTap(cell, rules, 20).board[cell])
    }

    @Test
    fun doubleTapWithoutPrecedingTapJustTogglesQueen() {
        val game = start().tap(0, rules, 0).doubleTap(solutionCell(4), rules, 10)
        assertEquals(CellState.MARKED_X, game.board[0])
        assertEquals(CellState.QUEEN, game.board[solutionCell(4)])
        assertEquals(2, game.history.size)
    }

    @Test
    fun doubleTapOnWrongCellCostsOneHeart() {
        val wrong = harmlessWrongCell()
        val game = start().tap(wrong, rules, 0).doubleTap(wrong, rules, 10)
        assertEquals(CellState.QUEEN, game.board[wrong])
        assertEquals(GameState.MAX_HEARTS - 1, game.hearts)
        assertTrue(wrong in game.errorCells())
    }

    @Test
    fun swipeMarksEmptyCellsAsOneUndoStep() {
        val rowCells = (0 until 8).map { puzzle.index(5, it) }
        val game = start().markCells(rowCells, rules, 0)
        assertTrue(rowCells.all { game.board[it] == CellState.MARKED_X })
        assertEquals(8, game.board.cells.count { it == CellState.MARKED_X })
        assertEquals(1, game.history.size)
        assertEquals(GameEvent.MARK, game.eventSince(start()))
        assertTrue(game.undo(rules, 10).board.cells.all { it == CellState.EMPTY })
    }

    @Test
    fun swipeKeepsQueensAndExistingMarksAndSkipsNoOps() {
        val colCells = (0 until 8).map { puzzle.index(it, 3) }
        val queen = colCells[2]
        val marked = colCells[4]
        val base = start().toggleQueen(queen, rules, 0).tap(marked, rules, 0)
        val game = base.markCells(colCells, rules, 10)
        assertEquals(CellState.QUEEN, game.board[queen])
        assertEquals(CellState.MARKED_X, game.board[marked])
        assertEquals(7, colCells.count { game.board[it] == CellState.MARKED_X })
        // Undo resets only the newly marked cells
        val undone = game.undo(rules, 20)
        assertEquals(CellState.QUEEN, undone.board[queen])
        assertEquals(CellState.MARKED_X, undone.board[marked])
        assertEquals(1, colCells.count { undone.board[it] == CellState.MARKED_X })
        // Nothing to mark -> no new move
        assertEquals(game, game.markCells(colCells, rules, 30))
    }

    @Test
    fun swipeIsIgnoredAfterGameEnds() {
        var game = start()
        for (row in 0 until 8) game = game.toggleQueen(solutionCell(row), rules, 0)
        assertEquals(game, game.markCells(listOf(puzzle.index(0, 0)), rules, 0))
        assertEquals(game, game.clearCells(listOf(puzzle.index(0, 0)), rules, 0))
        assertEquals(game, game.toggleCells(listOf(puzzle.index(0, 0)), rules, 0))
    }

    @Test
    fun swipeBackClearsMarkedCellsAsOneUndoStep() {
        val rowCells = (0 until 8).map { puzzle.index(5, it) }
        val marked = start().markCells(rowCells, rules, 0)
        val cleared = marked.clearCells(rowCells, rules, 10)
        assertTrue(cleared.board.cells.all { it == CellState.EMPTY })
        assertEquals(marked.history.size + 1, cleared.history.size)
        // Undo brings the marks back
        assertTrue(rowCells.all { cleared.undo(rules, 20).board[it] == CellState.MARKED_X })
        // Nothing to clear -> no new move
        assertEquals(cleared, cleared.clearCells(rowCells, rules, 30))
    }

    @Test
    fun clearCellsKeepsQueensAndSkipsEmptyCells() {
        val colCells = (0 until 8).map { puzzle.index(it, 3) }
        val queen = colCells[2]
        val marked = colCells[4]
        val base = start().toggleQueen(queen, rules, 0).tap(marked, rules, 0)
        val cleared = base.clearCells(colCells, rules, 10)
        assertEquals(CellState.QUEEN, cleared.board[queen])
        assertEquals(CellState.EMPTY, cleared.board[marked])
        assertEquals(0, cleared.board.cells.count { it == CellState.MARKED_X })
    }

    @Test
    fun brushFromCrownTogglesTouchedCellsAndLeavesCrowns() {
        val queen = solutionCell(2)
        val a = (0 until 64).first { it != queen }
        val b = (0 until 64).first { it != queen && it != a }
        val game = start().toggleQueen(queen, rules, 0).toggleCells(listOf(queen, a, b), rules, 10)
        assertEquals(CellState.QUEEN, game.board[queen])
        assertEquals(CellState.MARKED_X, game.board[a])
        assertEquals(CellState.MARKED_X, game.board[b])
        // Brushing again over the same cells removes the marks
        val again = game.toggleCells(listOf(queen, a, b), rules, 20)
        assertEquals(CellState.EMPTY, again.board[a])
        assertEquals(CellState.EMPTY, again.board[b])
        // One move per brush
        assertEquals(game.history.size + 1, again.history.size)
        assertEquals(CellState.MARKED_X, again.undo(rules, 30).board[a])
    }
}
