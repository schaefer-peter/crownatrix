package de.schaefer.crownatrix.engine

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    private fun state(puzzle: Puzzle, xMarks: Set<Int> = emptySet(), queens: Set<Int> = emptySet()): GameState {
        val cells = List(puzzle.size * puzzle.size) { CellState.EMPTY }.toMutableList()
        xMarks.forEach { cells[it] = CellState.MARKED_X }
        queens.forEach { cells[it] = CellState.QUEEN }
        return GameState(Board(puzzle, cells))
    }

    private fun hint(
        puzzle: Puzzle,
        xMarks: Set<Int> = emptySet(),
        queens: Set<Int> = emptySet(),
        preference: HintPreference = HintPreference.BALANCED,
    ): Hint? = HintAnalyzer.nextHint(state(puzzle, xMarks, queens), preference)

    private fun region(index: Int) = HintUnit(HintTarget.REGION, index)
    private fun row(index: Int) = HintUnit(HintTarget.ROW, index)
    private fun column(index: Int) = HintUnit(HintTarget.COLUMN, index)

    @Test
    fun wrongCrownIsReportedBeforeAnyPattern() {
        val h = hint(puzzle, queens = setOf(3))!!
        assertEquals(HintAction.REMOVE_CROWN, h.action)
        assertEquals(HintReason.WRONG_CROWN, h.reason)
        assertTrue(h.highlight.isEmpty())
        assertEquals(listOf(3), h.targetCells)
    }

    @Test
    fun allWrongCrownsAreReported() {
        val h = hint(puzzle, queens = setOf(1, 3))!!
        assertEquals(HintAction.REMOVE_CROWN, h.action)
        assertEquals(HintReason.WRONG_CROWN, h.reason)
        assertEquals(listOf(1, 3), h.targetCells)
    }

    @Test
    fun xMarkOnSolutionCellIsReportedInsteadOfGuessing() {
        val h = hint(puzzle, xMarks = setOf(2))!!
        assertEquals(HintAction.REMOVE_X, h.action)
        assertEquals(HintReason.WRONG_MARK, h.reason)
        assertTrue(h.highlight.isEmpty())
        assertEquals(listOf(2), h.targetCells)
    }

    @Test
    fun allWrongXMarkingsOnSolutionCellsAreReported() {
        val h = hint(puzzle, xMarks = setOf(2, 4, 8, 9, 10, 11))!!
        assertEquals(HintAction.REMOVE_X, h.action)
        assertEquals(HintReason.WRONG_MARK, h.reason)
        assertEquals(listOf(2, 4, 11), h.targetCells)
    }

    @Test
    fun singleCandidateInRegion() {
        // Region 0 has cells 0, 1 and 4; its solution cell is 4.
        val h = hint(puzzle, xMarks = setOf(0, 1))!!
        assertEquals(HintAction.PLACE_CROWN, h.action)
        assertEquals(HintReason.SINGLE_CANDIDATE, h.reason)
        assertEquals(listOf(region(0)), h.highlight)
        assertTrue(h.affected.isEmpty())
        assertEquals(listOf(4), h.targetCells)
    }

    @Test
    fun singleCandidateInRow() {
        // Row 2 has its solution crown in column 3 (cell 11).
        val h = hint(puzzle, xMarks = setOf(8, 9, 10))!!
        assertEquals(HintAction.PLACE_CROWN, h.action)
        assertEquals(HintReason.SINGLE_CANDIDATE, h.reason)
        assertEquals(listOf(row(2)), h.highlight)
        assertEquals(listOf(11), h.targetCells)
    }

    @Test
    fun singleCandidateInColumn() {
        // Column 0 has its solution crown in row 1 (cell 4).
        val h = hint(puzzle, xMarks = setOf(0, 8, 12))!!
        assertEquals(HintAction.PLACE_CROWN, h.action)
        assertEquals(HintReason.SINGLE_CANDIDATE, h.reason)
        assertEquals(listOf(column(0)), h.highlight)
        assertEquals(listOf(4), h.targetCells)
    }

    @Test
    fun regionConfinedToRowMarksTheRestOfTheRow() {
        // Marking cell 8 leaves region 3 with candidates 12, 13 and 14, all in row 3.
        val h = hint(puzzle, xMarks = setOf(8))!!
        assertEquals(HintAction.MARK_X, h.action)
        assertEquals(HintReason.REGION_TO_LINE_ELIMINATION, h.reason)
        assertEquals(listOf(region(3)), h.highlight)
        assertEquals(listOf(row(3)), h.affected)
        assertEquals(listOf(15), h.targetCells)
    }

    @Test
    fun regionConfinedToColumnMarksTheRestOfTheColumn() {
        // Cell 10 is also marked so that the column-3 pattern has nothing left to eliminate.
        val h = hint(puzzle, xMarks = setOf(1, 10))!!
        assertEquals(HintAction.MARK_X, h.action)
        assertEquals(HintReason.REGION_TO_LINE_ELIMINATION, h.reason)
        assertEquals(listOf(region(0)), h.highlight)
        assertEquals(listOf(column(0)), h.affected)
        assertEquals(listOf(8, 12), h.targetCells)
    }

    @Test
    fun rowConfinedToRegionMarksTheRestOfTheRegion() {
        // Cell 10 is marked too so the competing column-3 pattern is already resolved.
        val h = hint(puzzle, xMarks = setOf(10, 15))!!
        assertEquals(HintAction.MARK_X, h.action)
        assertEquals(HintReason.LINE_TO_REGION_ELIMINATION, h.reason)
        assertEquals(listOf(row(3)), h.highlight)
        assertEquals(listOf(region(3)), h.affected)
        assertEquals(listOf(8), h.targetCells)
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
    fun threeRegionsInThreeRowsMarkTheRestOfThoseRows() {
        val puzzle = PuzzleGenerator(Random(17)).generate(6)
        val marks = setOf(24, 32, 14, 33, 17, 16, 11, 31, 2, 28, 8)
        val h = HintAnalyzer.nextHint(state(puzzle, xMarks = marks))!!
        assertEquals(HintAction.MARK_X, h.action)
        assertEquals(HintReason.TRIPLE_REGIONS_TO_LINES_ELIMINATION, h.reason)
        assertEquals(listOf(region(3), region(4), region(5)), h.highlight)
        assertEquals(listOf(row(3), row(4), row(5)), h.affected)
        assertEquals(listOf(18, 19, 25), h.targetCells)
    }

    @Test
    fun blockingEliminationAvoidsRevealingASolutionCell() {
        val h = hint(pairPuzzle)!!
        assertEquals(HintAction.MARK_X, h.action)
        assertEquals(HintReason.BLOCKING_ELIMINATION, h.reason)
        assertEquals(listOf(region(0)), h.highlight)
        assertEquals(listOf(5), h.targetCells)
    }

    @Test
    fun blockingEliminationUsesAdjacencyAndUnits() {
        val puzzle = PuzzleGenerator(Random(17)).generate(6)
        val marks = setOf(19, 29, 25, 7, 8, 2, 32, 17, 3, 24, 4)
        val h = HintAnalyzer.nextHint(state(puzzle, xMarks = marks))!!
        assertEquals(HintAction.MARK_X, h.action)
        assertEquals(HintReason.BLOCKING_ELIMINATION, h.reason)
        assertEquals(listOf(region(1)), h.highlight)
        assertEquals(listOf(16), h.targetCells)
    }

    @Test
    fun preferenceCanChooseBetweenCrownAndMarkHints() {
        val balanced = hint(puzzle, xMarks = setOf(0, 1))!!
        assertEquals(HintAction.PLACE_CROWN, balanced.action)
        assertEquals(HintReason.SINGLE_CANDIDATE, balanced.reason)

        val crowns = hint(puzzle, xMarks = setOf(0, 1), preference = HintPreference.CROWNS_FIRST)!!
        assertEquals(HintAction.PLACE_CROWN, crowns.action)

        val marks = hint(puzzle, xMarks = setOf(0, 1), preference = HintPreference.MARKS_FIRST)!!
        assertEquals(HintAction.MARK_X, marks.action)
    }

    @Test
    fun preferenceBalancedStillUsesFewerTargetsBeforeProximity() {
        val h = hint(puzzle, xMarks = setOf(15))!!
        assertEquals(HintAction.MARK_X, h.action)
        assertEquals(HintReason.LINE_TO_REGION_ELIMINATION, h.reason)
        assertEquals(listOf(column(3)), h.highlight)
        assertEquals(listOf(10), h.targetCells)
    }

    @Test
    fun noHintOnASolvedBoard() {
        val solved = Board(puzzle, List(16) { CellState.EMPTY }.toMutableList().also {
            listOf(2, 4, 11, 13).forEach { cell -> it[cell] = CellState.QUEEN }
        })
        assertEquals(null, HintAnalyzer.nextHint(GameState(solved)))
    }

    @Test
    fun partialMovesNarrowTheHintAndUnrelatedMovesClearIt() {
        val initial = state(puzzle, xMarks = setOf(1, 10))
        val h = HintAnalyzer.nextHint(initial)!!
        assertEquals(listOf(8, 12), h.targetCells)

        val partiallyDone = initial.markCells(listOf(8))
        val narrowed = h.afterMove(partiallyDone.board)!!
        assertEquals(listOf(12), narrowed.targetCells)

        val completed = partiallyDone.markCells(listOf(12))
        assertNull(h.afterMove(completed.board))

        val unrelated = initial.markCells(listOf(3))
        assertNull(h.afterMove(unrelated.board))
    }

    @Test
    fun preferredPatternHasTheFewestTargetCells() {
        // Column 3 is confined to region 2 and only cell 10 is left to eliminate there.
        val h = hint(puzzle, xMarks = setOf(1))!!
        assertEquals(HintAction.MARK_X, h.action)
        assertEquals(HintReason.LINE_TO_REGION_ELIMINATION, h.reason)
        assertEquals(listOf(column(3)), h.highlight)
        assertEquals(listOf(region(2)), h.affected)
        assertEquals(listOf(10), h.targetCells)
    }

    @Test
    fun correctionHintsAreFreeButDeductionHintsAreNot() {
        assertTrue(hint(puzzle, queens = setOf(3))!!.isFree)
        assertTrue(hint(puzzle, xMarks = setOf(2))!!.isFree)
        assertFalse(hint(puzzle, xMarks = setOf(0, 1))!!.isFree)
    }

    @Test
    fun wrongMarkHintNarrowsWhenOneMarkIsRemoved() {
        val initial = state(puzzle, xMarks = setOf(2, 4))
        val h = HintAnalyzer.nextHint(initial)!!
        assertEquals(HintReason.WRONG_MARK, h.reason)
        assertEquals(listOf(2, 4), h.targetCells)

        val fixedOne = initial.tap(2)
        assertEquals(listOf(4), h.afterMove(fixedOne.board)!!.targetCells)
        val fixedBoth = fixedOne.tap(4)
        assertNull(h.afterMove(fixedBoth.board))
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
                    HintAction.REMOVE_CROWN, HintAction.REMOVE_X, HintAction.WARN ->
                        throw AssertionError("unexpected warning for size $size seed $seed")
                }
                game = when (h.action) {
                    HintAction.PLACE_CROWN -> game.toggleQueen(h.targetCells.first())
                    HintAction.MARK_X -> game.markCells(h.targetCells)
                    HintAction.REMOVE_CROWN, HintAction.REMOVE_X, HintAction.WARN ->
                        throw AssertionError("unexpected warning for size $size seed $seed")
                }
            }
            assertTrue("size $size seed $seed", game.board.isSolved())
        }
    }

    @Test
    fun hintsNeverContradictTheSolutionOnRandomConsistentBoards() {
        val random = Random(42)
        for (seed in 1..4) {
            val puzzle = PuzzleGenerator(Random(seed)).generate(6)
            val puzzleCells = (0 until 36).filter { !puzzle.isSolutionCell(it) }
            repeat(40) {
                val cells = List(36) { CellState.EMPTY }.toMutableList()
                val xMarks = puzzleCells.shuffled(random).take(8)
                xMarks.forEach { cells[it] = CellState.MARKED_X }
                val game = GameState(Board(puzzle, cells))
                val h = HintAnalyzer.nextHint(game) ?: return@repeat
                when (h.action) {
                    HintAction.PLACE_CROWN -> assertTrue(puzzle.isSolutionCell(h.targetCells.first()))
                    HintAction.MARK_X -> h.targetCells.forEach { assertFalse(puzzle.isSolutionCell(it)) }
                    else -> Unit
                }
            }
        }
    }
}
