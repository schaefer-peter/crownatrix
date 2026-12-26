package de.schaefer.crownatrix.engine

/** A running game plus UI-related values that should be preserved when resuming. */
data class SavedGame(
    val game: GameState,
    val seconds: Int,
    val queenMode: Boolean,
    val hintsUsed: Int = 0,
    val mode: GameMode = GameMode.RANDOM,
    val hint: Hint? = null,
    val hintDetail: Boolean = false,
)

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
        val lines = mutableListOf(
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
        )
        val hint = saved.hint
        if (hint != null) {
            lines += listOf(
                "hintAction=${hint.action.name}",
                "hintReason=${hint.reason.name}",
                "hintHighlight=${encodeUnits(hint.highlight)}",
                "hintAffected=${encodeUnits(hint.affected)}",
                "hintTargets=${hint.targetCells.joinToString(",")}",
                "hintDetail=${saved.hintDetail}",
            )
        }
        return lines.joinToString("\n")
    }

    /** Restores a game. */
    fun deserialize(text: String, now: Long = 0L): SavedGame? = try {
        parse(text)
    } catch (_: RuntimeException) {
        null
    }

    private fun parse(text: String): SavedGame? {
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

        val game = GameState(board, hearts, history, GameStatus.PLAYING)
        // hintsUsed is optional so saves written before it existed still load.
        val hintsUsed = fields["hintsUsed"]?.toInt()?.coerceAtLeast(0) ?: 0
        val mode = fields["mode"]?.let { runCatching { GameMode.valueOf(it) }.getOrNull() }
            ?: if (fields["daily"]?.toBooleanStrictOrNull() == true) GameMode.DAILY else GameMode.RANDOM

        fun parseUnits(name: String): List<HintUnit>? {
            val value = fields[name] ?: return emptyList()
            if (value.isEmpty()) return emptyList()
            return value.split(",").map { entry ->
                val parts = entry.split(":")
                if (parts.size != 2) return null
                val kind = HintTarget.entries.firstOrNull { it.name == parts[0] } ?: return null
                val index = parts[1].toInt()
                if (index !in 0 until size) return null
                HintUnit(kind, index)
            }
        }
        val hint: Hint? = fields["hintAction"]?.let { actionName ->
            val action = HintAction.entries.firstOrNull { it.name == actionName } ?: return null
            val reasonName = fields["hintReason"] ?: return null
            val reason = HintReason.entries.firstOrNull { it.name == reasonName } ?: return null
            val highlight = parseUnits("hintHighlight") ?: return null
            val affected = parseUnits("hintAffected") ?: return null
            val targets = ints(fields["hintTargets"] ?: return null)
            if (targets.any { it !in 0 until cellCount } || targets.distinct().size != targets.size) return null
            Hint(action, reason, highlight, affected, targets)
        }
        val hintDetail = hint != null && fields["hintDetail"]?.toBooleanStrictOrNull() == true
        return SavedGame(
            game,
            field("seconds").toInt().coerceAtLeast(0),
            field("queenMode").toBooleanStrict(),
            hintsUsed,
            mode,
            hint,
            hintDetail,
        )
    }

    private fun encodeUnits(units: List<HintUnit>): String =
        units.joinToString(",") { "${it.kind.name}:${it.index}" }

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
