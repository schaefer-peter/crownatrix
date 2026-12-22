package com.example.meinpuzzle.engine

import kotlin.random.Random

/**
 * Erzeugt Rätsel mit genau einer Lösung:
 * 1. gültige Figurenplatzierung würfeln,
 * 2. N zusammenhängende Regionen um die Figuren wachsen lassen,
 * 3. per Solver prüfen; bei Mehrdeutigkeit gezielt Randzellen umhängen (Regionen bleiben zusammenhängend).
 *
 * [checkCancelled] darf eine Exception werfen, um die Generierung abzubrechen.
 */
class PuzzleGenerator(private val random: Random = Random.Default, private val maxRepairs: Int = MAX_REPAIRS) {

    fun generate(size: Int = Puzzle.DEFAULT_SIZE, checkCancelled: () -> Unit = {}): Puzzle {
        require(size >= Puzzle.MIN_SIZE) { "size must be >= ${Puzzle.MIN_SIZE}" }
        while (true) {
            checkCancelled()
            val queens = randomQueens(size)
            val regions = growRegions(size, queens)
            for (attempt in 0 until maxRepairs) {
                checkCancelled()
                val sols = Solver.solutions(size, regions.toList(), 2)
                if (sols.size == 1) return Puzzle(size, regions.toList(), queens)
                val alt = sols.first { it != queens }
                if (!repair(size, regions, queens, alt)) break
            }
        }
    }

    private fun randomQueens(size: Int): List<Int> {
        val cols = IntArray(size)
        fun place(row: Int, used: Int): Boolean {
            if (row == size) return true
            val prev = if (row > 0) cols[row - 1] else -10
            for (c in (0 until size).shuffled(random)) {
                if (used and (1 shl c) != 0 || Math.abs(c - prev) <= 1) continue
                cols[row] = c
                if (place(row + 1, used or (1 shl c))) return true
            }
            return false
        }
        check(place(0, 0)) { "no placement for size $size" }
        return cols.toList()
    }

    private fun growRegions(size: Int, queens: List<Int>): IntArray {
        val grid = IntArray(size * size) { -1 }
        queens.forEachIndexed { row, col -> grid[row * size + col] = row }
        var remaining = size * size - size
        while (remaining > 0) {
            val candidates = grid.indices.filter { grid[it] == -1 && neighbors(size, it).any { n -> grid[n] != -1 } }
            val cell = candidates.random(random)
            val source = neighbors(size, cell).filter { grid[it] != -1 }.random(random)
            grid[cell] = grid[source]
            remaining--
        }
        return grid
    }

    /**
     * Hängt eine Zelle der Alternativlösung in eine Nachbarregion um, sodass diese Alternative
     * (meist) ungültig wird. Die geplante Lösung bleibt gültig, da ihre Zellen nie bewegt werden.
     */
    private fun repair(size: Int, regions: IntArray, queens: List<Int>, alt: List<Int>): Boolean {
        val planted = queens.indices.map { it * size + queens[it] }.toSet()
        val targets = alt.indices.map { it * size + alt[it] }.filter { it !in planted }.shuffled(random)
        for (cell in targets) {
            val own = regions[cell]
            val options = neighbors(size, cell).map { regions[it] }.filter { it != own }.distinct().shuffled(random)
            for (newRegion in options) {
                if (staysConnected(size, regions, cell)) {
                    regions[cell] = newRegion
                    return true
                }
            }
        }
        return false
    }

    /** Prüft, ob die Region von [cell] zusammenhängend bleibt, wenn [cell] entfernt wird. */
    private fun staysConnected(size: Int, regions: IntArray, cell: Int): Boolean {
        val region = regions[cell]
        val cells = regions.indices.filter { regions[it] == region && it != cell }
        if (cells.isEmpty()) return false
        val seen = HashSet<Int>()
        val stack = ArrayDeque<Int>().apply { add(cells.first()) }
        seen += cells.first()
        while (stack.isNotEmpty()) {
            val cur = stack.removeLast()
            for (n in neighbors(size, cur)) {
                if (n != cell && regions[n] == region && seen.add(n)) stack.add(n)
            }
        }
        return seen.size == cells.size
    }

    private fun neighbors(size: Int, index: Int): List<Int> {
        val r = index / size
        val c = index % size
        val result = ArrayList<Int>(4)
        if (r > 0) result += index - size
        if (r < size - 1) result += index + size
        if (c > 0) result += index - 1
        if (c < size - 1) result += index + 1
        return result
    }

    companion object {
        const val MAX_REPAIRS = 50
    }
}
