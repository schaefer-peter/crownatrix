package de.schaefer.crownatrix.engine

/** A running game plus UI-related values that should be preserved when resuming. */
data class SavedGame(val game: GameState, val seconds: Int, val queenMode: Boolean, val hintsUsed: Int = 0, val mode: GameMode = GameMode.RANDOM)

/**
 * Text serialization of a running game (pure Kotlin, versioned, without JSON dependency).
 * Only games with status PLAYING are saved. Everything is validated on load; on any error
 * [deserialize] returns null and the app starts a new game.
 */
object GameSerializer {
    private const val VERSION = "v1"
    private const val EMPTY_CHAR = '.'
    private const val X_CHAR = 'x'
    private const val QUEEN_CHAR = 'Q'

    fun serialize(saved: SavedGame): String {
        val game = saved.game
        val puzzle = game.board.puzzle
        return listOf(
            VERSION,
            "size=${puzzle.size}",
            "regions=${puzzle.regions.joinToString(",")}",
            "solution=${puzzle.solution.joinToString(",")}",
            "cells=${game.board.cells.joinToString("") { encode(it).toString() }}",
            "hearts=${game.hearts}",
            "seconds=${saved.seconds}",
            "queenMode=${saved.queenMode}",
            "hintsUsed=${saved.hintsUsed}",
            "mode=${saved.mode.name}",
            "history=${game.history.joinToString("|") { move -> move.changes.joinToString(";") { "${it.index}:${encode(it.previous)}" } }}",
            "charged=${game.charged.joinToString(",") { "${it.first}-${it.second}" }}",
            "pending=${game.pending.keys.joinToString(",") { "${it.first}-${it.second}" }}",
        ).joinToString("\n")
    }

    /**
     * Restores a game. Conflicts within the grace period get a fresh grace period starting at [now],
     * since timestamps from an earlier process are not comparable.
     */
    fun deserialize(text: String, now: Long = 0L): SavedGame? = try {
        parse(text, now)
    } catch (_: RuntimeException) {
        null
    }

    private fun parse(text: String, now: Long): SavedGame? {
        val lines = text.lines()
        if (lines.firstOrNull() != VERSION) return null
        val fields = lines.drop(1).associate { line ->
            val eq = line.indexOf('=')
            line.substring(0, eq) to line.substring(eq + 1)
        }
        fun field(name: String): String = fields[name] ?: throw IllegalArgumentException("missing field $name")
        fun ints(value: String) = if (value.isEmpty()) emptyList() else value.split(",").map { it.toInt() }

        val size = field("size").toInt()
        val puzzle = Puzzle(size, ints(field("regions")), ints(field("solution")))
        val cellsText = field("cells")
        if (cellsText.length != size * size) return null
        val board = Board(puzzle, cellsText.map { decode(it) ?: return null })

        // Integrity: exactly one solution, and it matches the stored one.
        if (Solver.solutions(size, puzzle.regions, 2) != listOf(puzzle.solution)) return null

        val hearts = field("hearts").toInt()
        if (hearts !in 1..GameState.MAX_HEARTS || board.isSolved()) return null

        val cellCount = size * size
        val historyText = field("history")
        val history = if (historyText.isEmpty()) emptyList() else historyText.split("|").map { move ->
            Move(move.split(";").map { change ->
                val (index, prev) = change.split(":")
                val i = index.toInt()
                if (i !in 0 until cellCount || prev.length != 1) return null
                Change(i, decode(prev[0]) ?: return null)
            })
        }

        fun pairs(value: String): Set<ConflictPair> = if (value.isEmpty()) emptySet() else value.split(",").map {
            val (a, b) = it.split("-")
            a.toInt() to b.toInt()
        }.toSet()

        val conflicts = board.conflictPairs()
        val charged = pairs(field("charged")).filterTo(HashSet()) { it in conflicts }
        val pending = pairs(field("pending")).filter { it in conflicts && it !in charged }.associateWith { now }

        val game = GameState(board, hearts, history, GameStatus.PLAYING, charged, pending)
        // hintsUsed is optional so saves written before it existed still load.
        val hintsUsed = fields["hintsUsed"]?.toInt()?.coerceAtLeast(0) ?: 0
        val mode = fields["mode"]?.let { runCatching { GameMode.valueOf(it) }.getOrNull() }
            ?: if (fields["daily"]?.toBooleanStrictOrNull() == true) GameMode.DAILY else GameMode.RANDOM
        return SavedGame(game, field("seconds").toInt().coerceAtLeast(0), field("queenMode").toBooleanStrict(), hintsUsed, mode)
    }

    private fun encode(state: CellState) = when (state) {
        CellState.EMPTY -> EMPTY_CHAR
        CellState.MARKED_X -> X_CHAR
        CellState.QUEEN -> QUEEN_CHAR
    }

    private fun decode(c: Char) = when (c) {
        EMPTY_CHAR -> CellState.EMPTY
        X_CHAR -> CellState.MARKED_X
        QUEEN_CHAR -> CellState.QUEEN
        else -> null
    }
}
