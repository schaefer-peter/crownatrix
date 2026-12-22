package de.schaefer.crownatrix.engine

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HintAnalyzerTest {

    // 4x4 board with four connected regions; every region spans at least two rows and two columns.
    private val regions = listOf(
        0, 0, 1, 2,
        0, 1, 1, 2,
        3, 1, 2, 2,
        3, 3, 3, 2,
    )
    private val puzzle = Puzzle(4, regions, listOf(2, 0, 3, 1))

    // Second board used for the pair-elimination and fallback cases.
    private val pairRegions = listOf(
        0, 0, 1, 1,
        0, 1, 1, 2,
        3, 1, 2, 2,
        3, 3, 3, 2,
    )
    private val pairPuzzle = Puzzle(4, pairRegions, listOf(2, 0, 3, 1))

    private fun hint(puzzle: Puzzle, xMarks: Set<Int> = emptySet(), queens: Set<Int> = emptySet()): Hint? {
        val cells = List(puzzle.size * puzzle.size) { CellState.EMPTY }.toMutableList()
        xMarks.forEach { cells[it] = CellState.MARKED_X }
        queens.forEach { cells[it] = CellState.QUEEN }
        return HintAnalyzer.nextHint(GameState(Board(puzzle, cells)))
    }

    private fun region(index: Int) = HintUnit(HintTarget.REGION, index)
    private fun row(index: Int) = HintUnit(HintTarget.ROW, index)
    private fun column(index: Int) = HintUnit(HintTarget.COLUMN, index)

    @Test
    fun singleCandidateInRegion() {
        val h = hint(puzzle, xMarks = setOf(1, 4))!!
        assertEquals(HintAction.PLACE_CROWN, h.action)
        assertEquals(HintReason.SINGLE_CANDIDATE, h.reason)
        assertEquals(listOf(region(0)), h.highlight)
        assertTrue(h.affected.isEmpty())
        assertEquals(listOf(0), h.targetCells)
    }

    @Test
    fun singleCandidateInRow() {
        val h = hint(puzzle, xMarks = setOf(9, 10, 11))!!
        assertEquals(HintAction.PLACE_CROWN, h.action)
        assertEquals(HintReason.SINGLE_CANDIDATE, h.reason)
        assertEquals(listOf(row(2)), h.highlight)
        assertEquals(listOf(8), h.targetCells)
    }

    @Test
    fun singleCandidateInColumn() {
        val h = hint(puzzle, xMarks = setOf(4, 8, 12))!!
        assertEquals(HintAction.PLACE_CROWN, h.action)
        assertEquals(HintReason.SINGLE_CANDIDATE, h.reason)
        assertEquals(listOf(column(0)), h.highlight)
        assertEquals(listOf(0), h.targetCells)
    }

    @Test
    fun regionConfinedToRowMarksTheRestOfTheRow() {
        val h = hint(puzzle, xMarks = setOf(4))!!
        assertEquals(HintAction.MARK_X, h.action)
        assertEquals(HintReason.REGION_TO_LINE_ELIMINATION, h.reason)
        assertEquals(listOf(region(0)), h.highlight)
        assertEquals(listOf(row(0)), h.affected)
        assertEquals(listOf(2, 3), h.targetCells)
    }

    @Test
    fun regionConfinedToColumnMarksTheRestOfTheColumn() {
        val h = hint(puzzle, xMarks = setOf(1))!!
        assertEquals(HintAction.MARK_X, h.action)
        assertEquals(HintReason.REGION_TO_LINE_ELIMINATION, h.reason)
        assertEquals(listOf(region(0)), h.highlight)
        assertEquals(listOf(column(0)), h.affected)
        assertEquals(listOf(8, 12), h.targetCells)
    }

    @Test
    fun rowConfinedToRegionMarksTheRestOfTheRegion() {
        val h = hint(puzzle, xMarks = setOf(2, 3))!!
        assertEquals(HintAction.MARK_X, h.action)
        assertEquals(HintReason.LINE_TO_REGION_ELIMINATION, h.reason)
        assertEquals(listOf(row(0)), h.highlight)
        assertEquals(listOf(region(0)), h.affected)
        assertEquals(listOf(4), h.targetCells)
    }

    @Test
    fun twoRegionsInTwoRowsMarksTheRestOfThoseRows() {
        val h = hint(pairPuzzle, xMarks = setOf(7))!!
        assertEquals(HintAction.MARK_X, h.action)
        assertEquals(HintReason.PAIR_REGIONS_TO_LINES_ELIMINATION, h.reason)
        assertEquals(listOf(region(2), region(3)), h.highlight)
        assertEquals(listOf(row(2), row(3)), h.affected)
        assertEquals(listOf(9), h.targetCells)
    }

    @Test
    fun fallbackRevealsASolutionCellWhenNoPatternApplies() {
        val h = hint(pairPuzzle)!!
        assertEquals(HintAction.PLACE_CROWN, h.action)
        assertEquals(HintReason.SOLUTION_FALLBACK, h.reason)
        assertEquals(listOf(region(1)), h.highlight)
        assertEquals(listOf(2), h.targetCells)
    }

    @Test
    fun inconsistentBoardWarnsInsteadOfGuessing() {
        // Row 2 has been crossed out completely, so it can never hold a crown.
        val h = hint(puzzle, xMarks = setOf(8, 9, 10, 11))!!
        assertEquals(HintAction.WARN, h.action)
        assertEquals(HintReason.INCONSISTENT, h.reason)
        assertEquals(listOf(row(2)), h.highlight)
        assertTrue(h.targetCells.isEmpty())
    }

    @Test
    fun noHintOnASolvedBoard() {
        val solved = Board(puzzle, List(16) { CellState.EMPTY }.toMutableList().also {
            listOf(2, 4, 11, 13).forEach { cell -> it[cell] = CellState.QUEEN }
        })
        assertEquals(null, HintAnalyzer.nextHint(GameState(solved)))
    }

    @Test
    fun hintsSolveEveryGeneratedPuzzleWithoutContradictingTheSolution() {
        for (size in listOf(6, 8)) for (seed in 1..5) {
            val puzzle = PuzzleGenerator(Random(seed)).generate(size)
            var game = GameState(Board(puzzle))
            var steps = 0
            while (game.status == GameStatus.PLAYING && !game.board.isSolved() && steps++ < 2000) {
                val h = HintAnalyzer.nextHint(game) ?: break
                when (h.action) {
                    HintAction.PLACE_CROWN -> h.targetCells.forEach { assertTrue("size $size seed $seed", puzzle.isSolutionCell(it)) }
                    HintAction.MARK_X -> h.targetCells.forEach { assertFalse("size $size seed $seed", puzzle.isSolutionCell(it)) }
                    HintAction.WARN -> throw AssertionError("unexpected warning for size $size seed $seed")
                }
                game = when (h.action) {
                    HintAction.PLACE_CROWN -> game.toggleQueen(h.targetCells.first())
                    HintAction.MARK_X -> game.markCells(h.targetCells)
                    HintAction.WARN -> throw AssertionError("unexpected warning for size $size seed $seed")
                }
            }
            assertTrue("size $size seed $seed", game.board.isSolved())
        }
    }
}
