package de.schaefer.crownatrix.engine

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSerializerTest {
    private val puzzle = PuzzleGenerator(Random(5)).generate(8)
    private val rules = Rules(autoX = true)
    private fun solutionCell(row: Int) = puzzle.index(row, puzzle.solution[row])

    private fun midGame(): GameState {
        val badCol = (0 until 8).first { it != puzzle.solution[0] }
        return GameState(Board(puzzle))
            .tap(0, rules, 0)
            .toggleQueen(solutionCell(2), rules, 10)
            .markCells((0 until 8).map { puzzle.index(6, it) }, rules, 20)
            .toggleQueen(solutionCell(0), rules, 30)
            .toggleQueen(puzzle.index(0, badCol), rules, 40) // wrong crown, immediately costs a heart
    }

    @Test
    fun roundTripPreservesTheWholeGame() {
        val game = midGame()
        assertEquals(GameState.MAX_HEARTS - 1, game.hearts)
        val restored = GameSerializer.deserialize(
            GameSerializer.serialize(SavedGame(game, 123, true, 4)), now = 5000,
        )!!
        val g = restored.game
        assertEquals(123, restored.seconds)
        assertTrue(restored.queenMode)
        assertEquals(4, restored.hintsUsed)
        assertEquals(puzzle.regions, g.board.puzzle.regions)
        assertEquals(puzzle.solution, g.board.puzzle.solution)
        assertEquals(game.board.cells, g.board.cells)
        assertEquals(game.hearts, g.hearts)
        assertEquals(game.history, g.history)
        assertEquals(game.errorCells(), g.errorCells())
        assertEquals(GameStatus.PLAYING, g.status)
    }

    @Test
    fun restoredGameBehavesLikeTheOriginal() {
        val game = midGame()
        val g = GameSerializer.deserialize(GameSerializer.serialize(SavedGame(game, 0, false)))!!.game
        // Undo works across restart, also for multi-cell moves
        assertEquals(game.undo(rules).board.cells, g.undo(rules).board.cells)
        assertEquals(game.undo(rules).undo(rules).undo(rules).board.cells, g.undo(rules).undo(rules).undo(rules).board.cells)
        assertEquals(game.hearts, g.undo(rules).hearts)
    }

    @Test
    fun activeHintAndStageRoundTrip() {
        val game = midGame()
        val hint = HintAnalyzer.nextHint(game)!!
        val saved = SavedGame(game, 55, false, 2, GameMode.DAILY, hint, hintDetail = true)
        val restored = GameSerializer.deserialize(GameSerializer.serialize(saved))!!
        assertEquals(hint, restored.hint)
        assertTrue(restored.hintDetail)
        assertEquals(55, restored.seconds)
        assertEquals(2, restored.hintsUsed)
        assertEquals(GameMode.DAILY, restored.mode)
    }

    @Test
    fun rejectsCorruptHintFields() {
        val valid = GameSerializer.serialize(
            SavedGame(midGame(), 1, false, hint = HintAnalyzer.nextHint(midGame()))
        )
        assertNull(GameSerializer.deserialize(valid.replace("hintAction=", "hintAction=WRONG_")))
        assertNull(GameSerializer.deserialize(valid.replace("hintTargets=", "hintTargets=999,")))
    }

    @Test
    fun freshGameWithoutMovesRoundTrips() {
        val g = GameSerializer.deserialize(GameSerializer.serialize(SavedGame(GameState(Board(puzzle)), 0, false)))!!.game
        assertTrue(g.board.cells.all { it == CellState.EMPTY })
        assertTrue(g.history.isEmpty())
        assertEquals(GameState.MAX_HEARTS, g.hearts)
        assertTrue(g.errorCells().isEmpty())
    }

    @Test
    fun mistakesAndHeartsSurviveRoundTrip() {
        val wrong = puzzle.index(0, (0 until 8).first { it != puzzle.solution[0] })
        val game = GameState(Board(puzzle)).toggleQueen(wrong)
        val g = GameSerializer.deserialize(GameSerializer.serialize(SavedGame(game, 9, false)))!!.game
        assertEquals(GameState.MAX_HEARTS - 1, game.hearts)
        assertEquals(game.hearts, g.hearts)
        assertEquals(game.errorCells(), g.errorCells())
        assertEquals(game.hearts, g.undo().hearts)
    }

    @Test
    fun acceptsLegacySaveWithConflictFields() {
        val valid = GameSerializer.serialize(SavedGame(midGame(), 1, false))
        val legacy = valid + "\ncharged=\npending=0-7"
        val g = GameSerializer.deserialize(legacy)
        assertNotNull(g)
        assertEquals(midGame().hearts, g!!.game.hearts)
    }

    @Test
    fun rejectsGarbageAndCorruptedData() {
        val valid = GameSerializer.serialize(SavedGame(midGame(), 1, false))
        assertNotNull(GameSerializer.deserialize(valid))
        assertNull(GameSerializer.deserialize(""))
        assertNull(GameSerializer.deserialize("v1\nsize=abc"))
        assertNull(GameSerializer.deserialize("v2\n" + valid.substringAfter("\n")))
        assertNull(GameSerializer.deserialize(valid.replace("hearts=2", "hearts=0")))
        assertNull(GameSerializer.deserialize(valid.replace("hearts=2", "hearts=9")))
        assertNull(GameSerializer.deserialize(valid.lines().filterNot { it.startsWith("cells=") }.joinToString("\n")))
        assertNull(GameSerializer.deserialize(valid.take(valid.length / 2)))
        // Cells with invalid character
        val cellsLine = valid.lines().first { it.startsWith("cells=") }
        assertNull(GameSerializer.deserialize(valid.replace(cellsLine, "cells=" + "?".repeat(64))))
        // Solution does not match the regions
        val solLine = valid.lines().first { it.startsWith("solution=") }
        val wrong = puzzle.solution.reversed().let { if (it == puzzle.solution) it.drop(1) + it.first() else it }
        assertNull(GameSerializer.deserialize(valid.replace(solLine, "solution=" + wrong.joinToString(","))))
    }

    @Test
    fun rejectsAlreadySolvedBoard() {
        var board = Board(puzzle)
        for (row in 0 until 8) board = board.with(solutionCell(row), CellState.QUEEN)
        val text = GameSerializer.serialize(SavedGame(GameState(board), 10, false))
        assertNull(GameSerializer.deserialize(text))
    }
}
