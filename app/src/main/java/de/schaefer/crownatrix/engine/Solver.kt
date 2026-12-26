package de.schaefer.crownatrix.engine

/** Backtracking solver: one crown per row; column and region occupancy as bitmasks. */
object Solver {

    /** Returns up to [limit] different solutions (each as column per row). */
    fun solutions(size: Int, regions: List<Int>, limit: Int = 2): List<List<Int>> {
        require(regions.size == size * size) { "regions must have size*size entries" }
        require(size in 1..30) { "unsupported size" }
        if (limit <= 0 || regions.any { it !in 0 until size }) return emptyList()
        val found = ArrayList<List<Int>>()
        val cols = IntArray(size)

        fun place(row: Int, usedCols: Int, usedRegions: Int) {
            if (row == size) {
                found += cols.toList()
                return
            }
            val prev = if (row > 0) cols[row - 1] else -10
            for (c in 0 until size) {
                if (usedCols and (1 shl c) != 0) continue
                if (Math.abs(c - prev) <= 1) continue
                val region = regions[row * size + c]
                if (usedRegions and (1 shl region) != 0) continue
                cols[row] = c
                place(row + 1, usedCols or (1 shl c), usedRegions or (1 shl region))
                if (found.size >= limit) return
            }
        }
        place(0, 0, 0)
        return found
    }

    /**
     * Returns up to [limit] solutions compatible with the current [board]: placed crowns are
     * fixed and X marks disable their cell. Returns an empty list if the board is contradictory.
     */
    fun solutions(board: Board, limit: Int = 2): List<List<Int>> {
        require(limit > 0) { "limit must be positive" }
        val n = board.size
        val regions = board.puzzle.regions
        val fixed = IntArray(n) { -1 }
        for (r in 0 until n) for (c in 0 until n) {
            if (board[r * n + c] == CellState.QUEEN) {
                if (fixed[r] != -1) return emptyList()
                fixed[r] = c
            }
        }
        val found = ArrayList<List<Int>>()
        val cols = IntArray(n)

        fun place(row: Int, usedCols: Int, usedRegions: Int) {
            if (row == n) {
                found += cols.toList()
                return
            }
            val fixedCol = fixed[row]
            if (fixedCol != -1) {
                val col = fixedCol
                if (usedCols and (1 shl col) != 0) return
                if (row > 0 && Math.abs(col - cols[row - 1]) <= 1) return
                val region = regions[row * n + col]
                if (usedRegions and (1 shl region) != 0) return
                cols[row] = col
                place(row + 1, usedCols or (1 shl col), usedRegions or (1 shl region))
                return
            }
            val prev = if (row > 0) cols[row - 1] else -10
            for (c in 0 until n) {
                if (board[row * n + c] != CellState.EMPTY) continue
                if (usedCols and (1 shl c) != 0) continue
                if (Math.abs(c - prev) <= 1) continue
                val region = regions[row * n + c]
                if (usedRegions and (1 shl region) != 0) continue
                cols[row] = c
                place(row + 1, usedCols or (1 shl c), usedRegions or (1 shl region))
                if (found.size >= limit) return
            }
        }
        place(0, 0, 0)
        return found
    }

    fun hasSolution(board: Board): Boolean = solutions(board, 1).isNotEmpty()

    /** Number of solutions, capped at [limit] (default 2: 0 = none, 1 = unique, 2 = ambiguous). */
    fun countSolutions(size: Int, regions: List<Int>, limit: Int = 2): Int =
        solutions(size, regions, limit).size

    fun countSolutions(puzzle: Puzzle, limit: Int = 2): Int = countSolutions(puzzle.size, puzzle.regions, limit)

    fun hasUniqueSolution(puzzle: Puzzle): Boolean = countSolutions(puzzle) == 1
}
