package com.example.meinpuzzle.engine

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameStateTest {
    private val puzzle = PuzzleGenerator(Random(11)).generate(8)
    private val fair = Rules()
    private val strict = Rules(strict = true)
    private val autoX = Rules(autoX = true)
    private val grace = GameState.GRACE_MS

    private fun start() = GameState(Board(puzzle))
    private fun solutionCell(row: Int) = puzzle.index(row, puzzle.solution[row])

    /** Eine Zelle, die nicht zur Lösung gehört und keine Figur der Zeilen 0..[rows) berührt/teilt. */
    private fun harmlessWrongCell(): Int = (0 until 64).first { cell ->
        !puzzle.isSolutionCell(cell) &&
            start().toggleQueen(cell).board.conflicts().isEmpty()
    }

    /** Falsche Zelle, die mit der Lösungsfigur in [row] kollidiert (gleiche Zeile, andere Spalte). */
    private fun conflictingCellFor(row: Int): Int {
        val col = (0 until 8).first { it != puzzle.solution[row] }
        return puzzle.index(row, col)
    }

    // --- Konflikt-Erkennung -------------------------------------------------------------------

    @Test
    fun detectsAllConflictKinds() {
        val a = solutionCell(0)
        val sameRow = puzzle.index(0, (0 until 8).first { it != puzzle.solution[0] })
        val sameCol = puzzle.index((1 until 8).first { r -> r > 1 }, puzzle.solution[0])
        val diagonal = puzzle.index(1, puzzle.solution[0] + if (puzzle.solution[0] < 7) 1 else -1)
        // Gleiche Region ohne Zeilen-/Spalten-/Nachbarschaftsbezug (falls die Region so eine Zelle hat)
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
    fun conflictsAreMarkedImmediatelyInBothModes() {
        val game = start().toggleQueen(solutionCell(0), fair, 0).toggleQueen(conflictingCellFor(0), fair, 100)
        assertEquals(setOf(solutionCell(0), conflictingCellFor(0)), game.errorCells(strict = false))
        assertEquals(GameState.MAX_HEARTS, game.hearts)
    }

    // --- Fairer Modus --------------------------------------------------------------------------

    @Test
    fun fairModeDoesNotPenalizeDeviationFromSolution() {
        val wrong = harmlessWrongCell()
        val game = start().toggleQueen(wrong, fair, 0).settleConflicts(10 * grace)
        assertEquals(CellState.QUEEN, game.board[wrong])
        assertEquals(GameState.MAX_HEARTS, game.hearts)
        assertTrue(game.errorCells().isEmpty())
        assertEquals(GameStatus.PLAYING, game.status)
    }

    @Test
    fun newConflictCostsOneHeartOnlyAfterGracePeriod() {
        val game = start().toggleQueen(solutionCell(0), fair, 0).toggleQueen(conflictingCellFor(0), fair, 1000)
        assertEquals(GameState.MAX_HEARTS, game.hearts)
        assertEquals(GameState.MAX_HEARTS, game.settleConflicts(1000 + grace - 1).hearts)
        val settled = game.settleConflicts(1000 + grace)
        assertEquals(GameState.MAX_HEARTS - 1, settled.hearts)
        // Derselbe Konflikt wird nicht ein zweites Mal bestraft
        assertEquals(GameState.MAX_HEARTS - 1, settled.settleConflicts(100 * grace).hearts)
    }

    @Test
    fun resolvingConflictWithinGraceCostsNothing() {
        val bad = conflictingCellFor(0)
        val moved = start().toggleQueen(solutionCell(0), fair, 0)
            .toggleQueen(bad, fair, 1000)
            .toggleQueen(bad, fair, 1500) // Figur wieder entfernt
            .settleConflicts(10 * grace)
        assertEquals(GameState.MAX_HEARTS, moved.hearts)
        assertTrue(moved.pending.isEmpty())
    }

    @Test
    fun oneHeartPerMoveEvenWithSeveralConflicts() {
        // C teilt die Spalte mit A (Zeile 0) und die Zeile mit B (Zeile 5): zwei Konflikte durch einen Zug.
        val c = puzzle.index(5, puzzle.solution[0])
        val game = start().toggleQueen(solutionCell(0), fair, 0).toggleQueen(solutionCell(5), fair, 0)
            .toggleQueen(c, fair, 500)
        assertEquals(2, game.pending.size)
        assertEquals(GameState.MAX_HEARTS - 1, game.settleConflicts(500 + grace).hearts)
    }

    @Test
    fun conflictBetweenExistingQueensCanBeSolvedByRemovingOne() {
        val bad = conflictingCellFor(0)
        val game = start().toggleQueen(solutionCell(0), fair, 0).toggleQueen(bad, fair, 0)
            .settleConflicts(grace) // 1 Herz weg
        assertEquals(GameState.MAX_HEARTS - 1, game.hearts)
        val fixed = game.toggleQueen(bad, fair, grace + 10)
        assertTrue(fixed.errorCells().isEmpty())
        assertTrue(fixed.charged.isEmpty())
        // Erneutes Setzen ist ein neuer Konflikt und kostet erneut
        val again = fixed.toggleQueen(bad, fair, grace + 20).settleConflicts(3 * grace)
        assertEquals(GameState.MAX_HEARTS - 2, again.hearts)
    }

    @Test
    fun threeConflictsEndTheGame() {
        var game = start().toggleQueen(solutionCell(0), fair, 0)
        var t = 0L
        repeat(GameState.MAX_HEARTS) {
            val bad = conflictingCellFor(0)
            game = game.toggleQueen(bad, fair, t).settleConflicts(t + grace) // Konflikt entsteht und wird bezahlt
            game = game.toggleQueen(bad, fair, t + grace + 1) // entfernen, um erneut zu setzen
            t += 10 * grace
        }
        assertEquals(0, game.hearts)
        assertEquals(GameStatus.LOST, game.status)
        assertEquals(game, game.tap(0, fair, t))
    }

    // --- Strenger Modus ------------------------------------------------------------------------

    @Test
    fun strictModePenalizesDeviationImmediately() {
        val wrong = harmlessWrongCell()
        val game = start().toggleQueen(wrong, strict, 0)
        assertEquals(GameState.MAX_HEARTS - 1, game.hearts)
        assertTrue(wrong in game.errorCells(strict = true))
        assertFalse(wrong in game.errorCells(strict = false))
        assertEquals(GameEvent.MISTAKE, game.eventSince(start()))
    }

    @Test
    fun strictModeDoesNotChargeTwiceForTheFollowUpConflict() {
        val bad = conflictingCellFor(0)
        val game = start().toggleQueen(solutionCell(0), strict, 0).toggleQueen(bad, strict, 10)
        assertEquals(GameState.MAX_HEARTS - 1, game.hearts)
        assertEquals(GameState.MAX_HEARTS - 1, game.settleConflicts(10 * grace).hearts)
    }

    @Test
    fun strictModeAllowsSolutionPlacements() {
        var game = start()
        for (row in 0 until 8) game = game.toggleQueen(solutionCell(row), strict, 0)
        assertEquals(GameStatus.WON, game.status)
        assertEquals(GameState.MAX_HEARTS, game.hearts)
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
        val bad = conflictingCellFor(0)
        val paid = start().toggleQueen(solutionCell(0), fair, 0).toggleQueen(bad, fair, 0).settleConflicts(grace)
        assertEquals(GameState.MAX_HEARTS - 1, paid.hearts)
        val undone = paid.undo(fair, grace + 5)
        assertEquals(CellState.EMPTY, undone.board[bad])
        assertEquals(GameState.MAX_HEARTS - 1, undone.hearts)
        assertEquals(GameState.MAX_HEARTS - 1, undone.undo(fair, grace + 6).hearts)
    }

    @Test
    fun undoWithinGraceAvoidsPenaltyButStrictPenaltyStays() {
        val bad = conflictingCellFor(0)
        val fairGame = start().toggleQueen(solutionCell(0), fair, 0).toggleQueen(bad, fair, 100).undo(fair, 200)
        assertEquals(GameState.MAX_HEARTS, fairGame.settleConflicts(10 * grace).hearts)

        val wrong = harmlessWrongCell()
        val strictGame = start().toggleQueen(wrong, strict, 0).undo(strict, 10)
        assertEquals(GameState.MAX_HEARTS - 1, strictGame.hearts)
    }

    @Test
    fun undoRestoringAQueenCanRecreateAConflictAsNewPending() {
        val bad = conflictingCellFor(0)
        val a = solutionCell(0)
        // bad zuerst, dann a entfernen? -> a setzen (Konflikt), a entfernen, undo stellt a wieder her
        var game = start().toggleQueen(bad, fair, 0).toggleQueen(a, fair, 0).settleConflicts(grace)
        game = game.toggleQueen(a, fair, grace + 1) // a entfernt, Konflikt gelöst
        val restored = game.undo(fair, grace + 2) // a wieder da -> neuer Konflikt, noch kein Abzug
        assertEquals(game.hearts, restored.hearts)
        assertEquals(1, restored.pending.size)
    }

    // --- Events / Spielende --------------------------------------------------------------------

    @Test
    fun eventsReflectTransitions() {
        val s0 = start()
        val x = s0.tap(0, fair, 0)
        assertEquals(GameEvent.MARK, x.eventSince(s0))
        assertNull(x.tap(0, fair, 0).eventSince(x))
        val good = s0.toggleQueen(solutionCell(0), fair, 0)
        assertEquals(GameEvent.QUEEN, good.eventSince(s0))
        assertNull(good.undo(fair, 0).eventSince(good))
        val conflict = good.toggleQueen(conflictingCellFor(0), fair, 0)
        assertEquals(GameEvent.CONFLICT, conflict.eventSince(good))
        assertEquals(GameEvent.MISTAKE, conflict.settleConflicts(grace).eventSince(conflict))

        var game = s0
        for (row in 0 until 7) game = game.toggleQueen(solutionCell(row), fair, 0)
        val last = game.toggleQueen(solutionCell(7), fair, 0)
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
    fun autoXInFairModeDoesNotRevealWhetherQueenIsCorrect() {
        val wrong = harmlessWrongCell()
        val game = start().toggleQueen(wrong, autoX, 0)
        assertTrue(GameState.blockedCells(puzzle, wrong).all { game.board[it] == CellState.MARKED_X })
    }

    // --- Doppeltipp und Wischen ----------------------------------------------------------------

    @Test
    fun doubleTapReplacesFirstTapWithQueenAndUndoesInOneStep() {
        val cell = solutionCell(2)
        val first = start().tap(cell, fair, 0)
        assertEquals(CellState.MARKED_X, first.board[cell])
        val game = first.doubleTap(cell, fair, 100)
        assertEquals(CellState.QUEEN, game.board[cell])
        assertEquals(1, game.history.size)
        assertEquals(GameEvent.QUEEN, game.eventSince(first))
        assertTrue(game.undo(fair, 200).board.cells.all { it == CellState.EMPTY })
    }

    @Test
    fun doubleTapOnMarkedCellAndOnQueen() {
        val cell = solutionCell(2)
        val marked = start().tap(cell, fair, 0)
        // Zelle war schon X: erster Tipp -> leer, zweiter -> Figur (ursprünglicher X-Zustand wird beim Undo erhalten)
        val game = marked.tap(cell, fair, 10).doubleTap(cell, fair, 20)
        assertEquals(CellState.QUEEN, game.board[cell])
        assertEquals(CellState.MARKED_X, game.undo(fair, 30).board[cell])
        // Doppeltipp auf eine Figur entfernt sie wieder (wie einfaches Umschalten)
        val queen = start().toggleQueen(cell, fair, 0)
        assertEquals(CellState.EMPTY, queen.tap(cell, fair, 10).doubleTap(cell, fair, 20).board[cell])
    }

    @Test
    fun doubleTapWithoutPrecedingTapJustTogglesQueen() {
        val game = start().tap(0, fair, 0).doubleTap(solutionCell(4), fair, 10)
        assertEquals(CellState.MARKED_X, game.board[0])
        assertEquals(CellState.QUEEN, game.board[solutionCell(4)])
        assertEquals(2, game.history.size)
    }

    @Test
    fun swipeMarksEmptyCellsAsOneUndoStep() {
        val rowCells = (0 until 8).map { puzzle.index(5, it) }
        val game = start().markCells(rowCells, fair, 0)
        assertTrue(rowCells.all { game.board[it] == CellState.MARKED_X })
        assertEquals(8, game.board.cells.count { it == CellState.MARKED_X })
        assertEquals(1, game.history.size)
        assertEquals(GameEvent.MARK, game.eventSince(start()))
        assertTrue(game.undo(fair, 10).board.cells.all { it == CellState.EMPTY })
    }

    @Test
    fun swipeKeepsQueensAndExistingMarksAndSkipsNoOps() {
        val colCells = (0 until 8).map { puzzle.index(it, 3) }
        val queen = colCells[2]
        val marked = colCells[4]
        val base = start().toggleQueen(queen, fair, 0).tap(marked, fair, 0)
        val game = base.markCells(colCells, fair, 10)
        assertEquals(CellState.QUEEN, game.board[queen])
        assertEquals(CellState.MARKED_X, game.board[marked])
        assertEquals(7, colCells.count { game.board[it] == CellState.MARKED_X })
        // Undo stellt nur die neu markierten Zellen zurück
        val undone = game.undo(fair, 20)
        assertEquals(CellState.QUEEN, undone.board[queen])
        assertEquals(CellState.MARKED_X, undone.board[marked])
        assertEquals(1, colCells.count { undone.board[it] == CellState.MARKED_X })
        // Nichts zu markieren -> kein neuer Zug
        assertEquals(game, game.markCells(colCells, fair, 30))
    }

    @Test
    fun swipeIsIgnoredAfterGameEnds() {
        var game = start()
        for (row in 0 until 8) game = game.toggleQueen(solutionCell(row), fair, 0)
        assertEquals(game, game.markCells(listOf(puzzle.index(0, 0)), fair, 0))
    }
}
