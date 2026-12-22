package de.schaefer.crownatrix.engine

import kotlin.random.Random

/**
 * The shared daily puzzle: a fixed board size, seeded by the calendar day so every player gets the
 * same board. Deterministic for a given day.
 */
object DailyPuzzle {
    const val SIZE = 8

    fun puzzle(day: Int): Puzzle = PuzzleGenerator(Random(day.toLong())).generate(SIZE)
}
