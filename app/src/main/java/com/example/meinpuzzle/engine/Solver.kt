package com.example.meinpuzzle.engine

/** Backtracking-Solver: je Zeile eine Figur; Spalten- und Regionsbelegung als Bitmasken. */
object Solver {

    /** Liefert bis zu [limit] verschiedene Lösungen (jeweils Spalte pro Zeile). */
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

    /** Anzahl Lösungen, gedeckelt bei [limit] (Standard 2: 0 = keine, 1 = eindeutig, 2 = mehrdeutig). */
    fun countSolutions(size: Int, regions: List<Int>, limit: Int = 2): Int =
        solutions(size, regions, limit).size

    fun countSolutions(puzzle: Puzzle, limit: Int = 2): Int = countSolutions(puzzle.size, puzzle.regions, limit)

    fun hasUniqueSolution(puzzle: Puzzle): Boolean = countSolutions(puzzle) == 1
}
