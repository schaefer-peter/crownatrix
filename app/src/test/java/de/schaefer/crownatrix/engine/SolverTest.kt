package de.schaefer.crownatrix.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SolverTest {

    // 4x4 with exactly one solution: columns per row = 1, 3, 0, 2
    private val unique4 = listOf(
        0, 0, 1, 1,
        0, 0, 1, 1,
        2, 2, 1, 1,
        2, 2, 3, 3,
    )

    @Test
    fun noSolutionWhenRegionsAreRows() {
        // Each region = one row: column rule + non-touching yields no solution on 3x3.
        val rows = List(9) { it / 3 }
        assertEquals(0, Solver.countSolutions(3, rows))
    }

    @Test
    fun noSolutionForSingleRegionDuplicates() {
        // All cells in region 0: multiple crowns in one region are forbidden.
        assertEquals(0, Solver.countSolutions(4, List(16) { 0 }))
    }

    @Test
    fun countsUniqueSolution() {
        assertEquals(1, Solver.countSolutions(4, unique4))
        assertEquals(listOf(1, 3, 0, 2), Solver.solutions(4, unique4, 5).single())
    }

    @Test
    fun countsMultipleSolutionsAndCapsAtLimit() {
        // Regions as column strips on 5x5: multiple solutions (rotations of the knight pattern).
        val columns = List(25) { it % 5 }
        assertTrue(Solver.countSolutions(5, columns, 100) > 1)
        assertEquals(2, Solver.countSolutions(5, columns))
    }

    @Test
    fun foundSolutionsObeyAllRules() {
        val columns = List(25) { it % 5 }
        for (sol in Solver.solutions(5, columns, 100)) {
            val puzzle = Puzzle(5, columns, sol)
            val queens = sol.mapIndexed { r, c -> r * 5 + c }
            for (i in queens.indices) for (j in i + 1 until queens.size) {
                assertFalse(RuleChecker.conflict(puzzle, queens[i], queens[j]))
            }
        }
    }

    @Test
    fun boardDetectsRuleViolations() {
        val puzzle = Puzzle(4, unique4, listOf(1, 3, 0, 2))
        // Diagonal contact (0,0) & (1,1)
        var board = Board(puzzle).with(0, CellState.QUEEN).with(5, CellState.QUEEN)
        assertEquals(setOf(0, 5), board.conflicts())
        // Same row
        board = Board(puzzle).with(0, CellState.QUEEN).with(3, CellState.QUEEN)
        assertEquals(setOf(0, 3), board.conflicts())
        // Same column
        board = Board(puzzle).with(0, CellState.QUEEN).with(12, CellState.QUEEN)
        assertEquals(setOf(0, 12), board.conflicts())
        // Same region 1 without touching/row/column: (0,2) and (2,3)
        board = Board(puzzle).with(2, CellState.QUEEN).with(11, CellState.QUEEN)
        assertEquals(setOf(2, 11), board.conflicts())
        // Valid partial placement: no conflict
        board = Board(puzzle).with(1, CellState.QUEEN).with(7, CellState.QUEEN)
        assertTrue(board.conflicts().isEmpty())
    }

    @Test
    fun boardAwareSolverRespectsCrownsAndXMarks() {
        val solution = listOf(1, 3, 0, 2)
        val puzzle = Puzzle(4, unique4, solution)
        assertEquals(listOf(solution), Solver.solutions(Board(puzzle), 5))

        // A crown on the solution cell fixes that row.
        val withCrown = Board(puzzle).with(puzzle.index(0, 1), CellState.QUEEN)
        assertEquals(listOf(solution), Solver.solutions(withCrown, 5))

        // An X on a solution cell makes the board unsolvable.
        val blocked = Board(puzzle).with(puzzle.index(0, 1), CellState.MARKED_X)
        assertFalse(Solver.hasSolution(blocked))

        // A wrong hypothetical crown makes the board unsolvable.
        val wrongCrown = Board(puzzle).with(puzzle.index(0, 0), CellState.QUEEN)
        assertFalse(Solver.hasSolution(wrongCrown))
    }

    @Test
    fun boardIsSolvedOnlyWithValidFullPlacement() {
        val sol = Solver.solutions(4, unique4).single()
        val puzzle = Puzzle(4, unique4, sol)
        var board = Board(puzzle)
        sol.forEachIndexed { r, c -> board = board.with(r * 4 + c, CellState.QUEEN) }
        assertTrue(board.isSolved())
        assertFalse(Board(puzzle).isSolved())
    }
}
