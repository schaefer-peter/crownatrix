package de.schaefer.crownatrix.engine

enum class CellState { EMPTY, MARKED_X, QUEEN }

/** How a game was started; only [DAILY] advances the streak, [WEEKLY] the weekly challenge. */
enum class GameMode { RANDOM, DAILY, WEEKLY, ARCHIVE }

/**
 * Immutable puzzle: [regions] contains the region ID (0 until size) of each cell, row by row;
 * [solution] contains the column of the crown for each row.
 */
class Puzzle(val size: Int, val regions: List<Int>, val solution: List<Int>) {
    init {
        require(size >= MIN_SIZE) { "size must be >= $MIN_SIZE" }
        require(regions.size == size * size) { "regions must have size*size entries" }
        require(regions.all { it in 0 until size }) { "region ids must be in 0 until size" }
        require(solution.size == size) { "solution must have one column per row" }
        require(solution.all { it in 0 until size }) { "solution column out of range" }
    }

    fun index(row: Int, col: Int) = row * size + col
    fun regionAt(index: Int) = regions[index]
    fun regionAt(row: Int, col: Int) = regions[index(row, col)]
    fun isSolutionCell(index: Int) = solution[index / size] == index % size

    companion object {
        const val MIN_SIZE = 4
        const val DEFAULT_SIZE = 8
        val SIZE_RANGE = 6..10
    }
}

/** Current player state on a [Puzzle]. Immutable. */
class Board(val puzzle: Puzzle, val cells: List<CellState> = List(puzzle.size * puzzle.size) { CellState.EMPTY }) {
    val size get() = puzzle.size

    init {
        require(cells.size == size * size) { "cells must have size*size entries" }
    }

    operator fun get(index: Int) = cells[index]

    fun with(index: Int, state: CellState): Board =
        Board(puzzle, cells.toMutableList().also { it[index] = state })

    val queens: List<Int> get() = cells.indices.filter { cells[it] == CellState.QUEEN }

    /** All pairs of crowns (a < b, cell indices) that violate a rule (row, column, region, or touching). */
    fun conflictPairs(): Set<Pair<Int, Int>> {
        val q = queens
        val result = HashSet<Pair<Int, Int>>()
        for (i in q.indices) {
            for (j in i + 1 until q.size) {
                if (RuleChecker.conflict(puzzle, q[i], q[j])) result += q[i] to q[j]
            }
        }
        return result
    }

    /** Indices of all crowns involved in at least one rule violation. */
    fun conflicts(): Set<Int> = conflictPairs().flatMapTo(HashSet()) { listOf(it.first, it.second) }

    fun isSolved(): Boolean = queens.size == size && conflicts().isEmpty()
}

object RuleChecker {
    /** Two crowns conflict if they share a row/column/region or touch (including diagonally). */
    fun conflict(puzzle: Puzzle, a: Int, b: Int): Boolean {
        val n = puzzle.size
        val dr = Math.abs(a / n - b / n)
        val dc = Math.abs(a % n - b % n)
        return dr == 0 || dc == 0 || (dr <= 1 && dc <= 1) || puzzle.regionAt(a) == puzzle.regionAt(b)
    }
}
