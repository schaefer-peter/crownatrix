package de.schaefer.crownatrix.engine

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeneratorTest {

    private fun generate(size: Int, seed: Int) = PuzzleGenerator(Random(seed)).generate(size)

    @Test
    fun generatedPuzzleHasValidSolutionAndIsUnique() {
        for (size in Puzzle.SIZE_RANGE) for (seed in 1..3) {
            val puzzle = generate(size, seed)
            assertEquals("size $size seed $seed", 1, Solver.countSolutions(puzzle))
            assertEquals(puzzle.solution, Solver.solutions(size, puzzle.regions, 2).single())
        }
    }

    @Test
    fun solutionHasOneQueenPerRowColumnRegionAndNoTouching() {
        val puzzle = generate(8, 42)
        val queens = puzzle.solution.mapIndexed { r, c -> puzzle.index(r, c) }
        assertEquals(8, puzzle.solution.toSet().size)
        assertEquals(8, queens.map { puzzle.regionAt(it) }.toSet().size)
        for (i in queens.indices) for (j in i + 1 until queens.size) {
            assertTrue(!RuleChecker.conflict(puzzle, queens[i], queens[j]))
        }
    }

    @Test
    fun regionsAreConnectedAndExactlyNRegionsExist() {
        for (size in Puzzle.SIZE_RANGE) {
            val puzzle = generate(size, 7)
            assertEquals(size, puzzle.regions.toSet().size)
            for (region in 0 until size) {
                val cells = puzzle.regions.indices.filter { puzzle.regions[it] == region }
                assertTrue(cells.isNotEmpty())
                assertEquals("region $region of size $size", cells.size, reachable(puzzle, cells.first()).size)
            }
        }
    }

    @Test
    fun differentSeedsGiveDifferentPuzzles() {
        assertTrue(generate(8, 1).regions != generate(8, 2).regions)
    }

    private fun reachable(puzzle: Puzzle, start: Int): Set<Int> {
        val n = puzzle.size
        val region = puzzle.regionAt(start)
        val seen = mutableSetOf(start)
        val stack = ArrayDeque(listOf(start))
        while (stack.isNotEmpty()) {
            val cur = stack.removeLast()
            val r = cur / n
            val c = cur % n
            listOf(r - 1 to c, r + 1 to c, r to c - 1, r to c + 1)
                .filter { (rr, cc) -> rr in 0 until n && cc in 0 until n }
                .map { (rr, cc) -> puzzle.index(rr, cc) }
                .filter { puzzle.regionAt(it) == region && seen.add(it) }
                .forEach { stack.add(it) }
        }
        return seen
    }

    @Test
    fun mainSizesProduceValidUniquePuzzlesWithDefaultRandom() {
        for (size in listOf(6, 8, 10)) repeat(5) {
            val puzzle = PuzzleGenerator().generate(size)
            assertEquals(size, puzzle.size)
            assertEquals("size $size", 1, Solver.countSolutions(puzzle))
            assertEquals(puzzle.solution, Solver.solutions(size, puzzle.regions, 2).single())
            assertEquals(size, puzzle.regions.toSet().size)
        }
    }

    @Test
    fun cancellationStopsGeneration() {
        var calls = 0
        try {
            PuzzleGenerator().generate(10) { if (++calls > 3) throw java.util.concurrent.CancellationException() }
            org.junit.Assert.fail("expected cancellation")
        } catch (_: java.util.concurrent.CancellationException) {
            assertTrue(calls > 3)
        }
    }
}
