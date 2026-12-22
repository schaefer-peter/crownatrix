package com.example.meinpuzzle.engine

enum class GameStatus { PLAYING, WON, LOST }

/** Rückgabe für Haptik/Feedback der UI. */
enum class GameEvent { MARK, QUEEN, CONFLICT, MISTAKE, WON, LOST }

/** Zelle [index] hatte vorher [previous]. */
data class Change(val index: Int, val previous: CellState)

/** Ein rückgängig machbarer Zug; kann mehrere Zellen umfassen (Figur + automatische X). */
data class Move(val changes: List<Change>)

/** Zwei sich widersprechende Figuren (Zellindizes, kleinerer zuerst). */
typealias ConflictPair = Pair<Int, Int>

/**
 * Regelvarianten:
 * - [autoX]: bei einer Figur ohne Konflikt gesperrte Felder automatisch mit X belegen.
 * - [strict]: sofortiger Herz-Abzug für jede Figur, die nicht zur Lösung gehört
 *   (aus = fair: nur Regelkonflikte kosten ein Herz).
 */
data class Rules(val autoX: Boolean = false, val strict: Boolean = false)

/**
 * Reine Spiellogik (unveränderlich), zeitgesteuert über explizite Zeitstempel [now] in Millisekunden.
 *
 * Fairer Modus: Ein neu entstandener Regelkonflikt wird sofort markiert, kostet aber erst nach der
 * Schonfrist [GRACE_MS] ein Herz ([settleConflicts]) – und nur, wenn er dann noch besteht. Wer die Figur
 * rechtzeitig verschiebt oder per Undo zurücknimmt, zahlt nichts. Bereits abgezogene Herzen werden nie erstattet.
 * Pro Zug wird höchstens ein Herz abgezogen, auch wenn dabei mehrere Konflikte entstehen.
 */
data class GameState(
    val board: Board,
    val hearts: Int = MAX_HEARTS,
    val history: List<Move> = emptyList(),
    val status: GameStatus = GameStatus.PLAYING,
    /** Konflikte, die bereits bezahlt sind (oder nicht mehr bezahlt werden müssen). */
    val charged: Set<ConflictPair> = emptySet(),
    /** Neue Konflikte innerhalb der Schonfrist, jeweils mit Entstehungszeit. */
    val pending: Map<ConflictPair, Long> = emptyMap(),
) {
    val canUndo get() = status == GameStatus.PLAYING && history.isNotEmpty()

    /** Zellen, die rot markiert werden: Regelkonflikte; im strengen Modus zusätzlich Figuren abseits der Lösung. */
    fun errorCells(strict: Boolean = false): Set<Int> =
        if (strict) board.conflicts() + board.queens.filter { !board.puzzle.isSolutionCell(it) } else board.conflicts()

    /** Einfaches Tippen: EMPTY ↔ X; eine Figur wird dabei entfernt. */
    fun tap(index: Int, rules: Rules = Rules(), now: Long = 0L): GameState = when (board[index]) {
        CellState.EMPTY -> set(index, CellState.MARKED_X, rules, now)
        CellState.MARKED_X, CellState.QUEEN -> set(index, CellState.EMPTY, rules, now)
    }

    /** Figur setzen bzw. entfernen. */
    fun toggleQueen(index: Int, rules: Rules = Rules(), now: Long = 0L): GameState =
        set(index, if (board[index] == CellState.QUEEN) CellState.EMPTY else CellState.QUEEN, rules, now)

    /**
     * Zweiter schneller Tipp auf dieselbe Zelle: nimmt die Wirkung des ersten Tippens zurück und schaltet
     * die Figur um. So ersetzt der Doppeltipp den ersten Zug (ein Zug, ein Undo-Schritt).
     */
    fun doubleTap(index: Int, rules: Rules = Rules(), now: Long = 0L): GameState {
        val firstTapped = history.lastOrNull()?.changes?.firstOrNull()?.index == index
        return (if (firstTapped) undo(rules, now) else this).toggleQueen(index, rules, now)
    }

    /** Wischen: setzt X auf alle leeren Zellen in [indices] als ein einziger Zug. Figuren und vorhandene X bleiben. */
    fun markCells(indices: Collection<Int>, rules: Rules = Rules(), now: Long = 0L): GameState {
        if (status != GameStatus.PLAYING) return this
        val targets = indices.distinct().filter { board[it] == CellState.EMPTY }
        if (targets.isEmpty()) return this
        val newBoard = targets.fold(board) { b, i -> b.with(i, CellState.MARKED_X) }
        val move = Move(targets.map { Change(it, CellState.EMPTY) })
        return track(newBoard, hearts, history + move, rules.strict, now)
    }

    /** Macht den letzten Zug samt aller dabei gesetzten Auto-X atomar rückgängig. Herzen werden nicht erstattet. */
    fun undo(rules: Rules = Rules(), now: Long = 0L): GameState {
        if (!canUndo) return this
        val move = history.last()
        val restored = move.changes.asReversed().fold(board) { b, c -> b.with(c.index, c.previous) }
        return track(restored, hearts, history.dropLast(1), rules.strict, now)
    }

    /** Zieht nach Ablauf der Schonfrist für noch bestehende neue Konflikte ein Herz pro verursachendem Zug ab. */
    fun settleConflicts(now: Long): GameState {
        if (status != GameStatus.PLAYING || pending.isEmpty()) return this
        val expired = pending.filter { now - it.value >= GRACE_MS }
        if (expired.isEmpty()) return this
        val newHearts = (hearts - expired.values.distinct().size).coerceAtLeast(0)
        return copy(
            hearts = newHearts,
            status = if (newHearts <= 0) GameStatus.LOST else GameStatus.PLAYING,
            charged = charged + expired.keys,
            pending = pending - expired.keys,
        )
    }

    /** Ereignis, das der Übergang von [old] nach this ausgelöst hat (null bei Entfernen, Undo, keiner Änderung). */
    fun eventSince(old: GameState): GameEvent? {
        if (this === old) return null
        return when {
            status == GameStatus.WON && old.status != GameStatus.WON -> GameEvent.WON
            status == GameStatus.LOST && old.status != GameStatus.LOST -> GameEvent.LOST
            hearts < old.hearts -> GameEvent.MISTAKE
            !madeMoveSince(old) -> null
            else -> when (board[history.last().changes.first().index]) {
                CellState.QUEEN ->
                    if ((pending.keys - old.pending.keys).isNotEmpty()) GameEvent.CONFLICT else GameEvent.QUEEN
                CellState.MARKED_X -> GameEvent.MARK
                CellState.EMPTY -> null
            }
        }
    }

    private fun madeMoveSince(old: GameState) =
        history.size > old.history.size ||
            (history.size == old.history.size && history.lastOrNull() !== old.history.lastOrNull())

    private fun set(index: Int, state: CellState, rules: Rules, now: Long): GameState {
        if (status != GameStatus.PLAYING || board[index] == state) return this
        var newBoard = board.with(index, state)
        val changes = arrayListOf(Change(index, board[index]))
        var newHearts = hearts
        if (state == CellState.QUEEN) {
            val deviates = !board.puzzle.isSolutionCell(index)
            if (rules.strict && deviates) newHearts--
            if (rules.autoX && index !in newBoard.conflicts()) {
                for (target in blockedCells(board.puzzle, index)) {
                    if (newBoard[target] == CellState.EMPTY) {
                        changes += Change(target, CellState.EMPTY)
                        newBoard = newBoard.with(target, CellState.MARKED_X)
                    }
                }
            }
        }
        return track(newBoard, newHearts, history + Move(changes), rules.strict, now)
    }

    /** Aktualisiert Konfliktverwaltung und Status nach einer Brettänderung. */
    private fun track(newBoard: Board, newHearts: Int, newHistory: List<Move>, strict: Boolean, now: Long): GameState {
        val current = newBoard.conflictPairs()
        var newCharged = charged.filterTo(HashSet()) { it in current }
        val newPending = pending.filterKeys { it in current }.toMutableMap()
        val fresh = current.filter { it !in newCharged && it !in newPending }
        // Streng: Abweichung wird schon beim Setzen bestraft, Folgekonflikte kosten nichts extra.
        if (strict) newCharged += fresh else fresh.forEach { newPending[it] = now }
        val newStatus = when {
            newBoard.isSolved() -> GameStatus.WON
            newHearts <= 0 -> GameStatus.LOST
            else -> GameStatus.PLAYING
        }
        return GameState(newBoard, newHearts, newHistory, newStatus, newCharged, newPending)
    }

    companion object {
        const val MAX_HEARTS = 3
        const val GRACE_MS = 1500L

        /** Alle Zellen, die durch eine Figur auf [index] gesperrt sind: Zeile, Spalte, Region und die 8 Nachbarn. */
        fun blockedCells(puzzle: Puzzle, index: Int): List<Int> =
            (0 until puzzle.size * puzzle.size).filter { it != index && RuleChecker.conflict(puzzle, index, it) }
    }
}
