package de.schaefer.crownatrix

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.schaefer.crownatrix.engine.Board
import de.schaefer.crownatrix.engine.CellState
import de.schaefer.crownatrix.engine.DailyPuzzle
import de.schaefer.crownatrix.engine.GameEvent
import de.schaefer.crownatrix.engine.GameMode
import de.schaefer.crownatrix.engine.GameSerializer
import de.schaefer.crownatrix.engine.SavedGame
import de.schaefer.crownatrix.engine.GameState
import de.schaefer.crownatrix.engine.GameStatus
import de.schaefer.crownatrix.engine.Hint
import de.schaefer.crownatrix.engine.HintAnalyzer
import de.schaefer.crownatrix.engine.Rules
import de.schaefer.crownatrix.engine.Puzzle
import de.schaefer.crownatrix.engine.PuzzleGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Two-stage hint display: nothing, the highlighted unit, or the full explanation. */
enum class HintStage { NONE, HIGHLIGHT, DETAIL }

data class UiState(
    val size: Int = Puzzle.DEFAULT_SIZE,
    /** null while a puzzle is being generated. */
    val game: GameState? = null,
    val seconds: Int = 0,
    val queenMode: Boolean = false,
    val settings: Settings = Settings(),
    /** Hints used in the current game (fairness counter). */
    val hintsUsed: Int = 0,
    /** Hint currently shown, or null. */
    val hint: Hint? = null,
    val hintStage: HintStage = HintStage.NONE,
    /** How the current game was started. */
    val mode: GameMode = GameMode.RANDOM,
    val stats: Stats = Stats(),
    /** Achievements unlocked by the just-finished game. */
    val newAchievements: List<Achievement> = emptyList(),
)

class PuzzleViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SettingsStore(application)
    private val gameStore = GameStore(application)
    private val statsStore = StatsStore(application)
    private val generator = PuzzleGenerator()
    private val initialSettings = store.load()
    private val _state = MutableStateFlow(
        UiState(size = initialSettings.boardSize, settings = initialSettings, stats = statsStore.load()),
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _events = Channel<GameEvent>(Channel.BUFFERED)
    val events: Flow<GameEvent> = _events.receiveAsFlow()

    private var generationJob: Job? = null
    private var prefetchJob: Job? = null
    private val prefetched = HashMap<Int, Puzzle>()
    @Volatile private var paused = false
    @Volatile private var generationId = 0
    private var lastTapIndex = -1
    private var lastTapAt = 0L

    init {
        val restored = gameStore.load()?.let { GameSerializer.deserialize(it, now()) }
        if (restored != null) {
            val size = restored.game.board.size
            _state.value = UiState(
                size = size,
                game = restored.game,
                seconds = restored.seconds,
                queenMode = restored.queenMode,
                settings = initialSettings.copy(boardSize = size),
                hintsUsed = restored.hintsUsed,
                hint = restored.hint,
                hintStage = when {
                    restored.hint == null -> HintStage.NONE
                    restored.hintDetail -> HintStage.DETAIL
                    else -> HintStage.HIGHLIGHT
                },
                mode = restored.mode,
                stats = _state.value.stats,
            )
            prefetch(size)
        } else {
            newGame(initialSettings.boardSize)
        }
        viewModelScope.launch {
            while (true) {
                delay(1000)
                if (!paused) {
                    _state.update { s ->
                        if (s.game?.status == GameStatus.PLAYING) s.copy(seconds = s.seconds + 1) else s
                    }
                }
            }
        }
    }

    fun newGame(size: Int = _state.value.size) {
        generationJob?.cancel()
        val id = ++generationId
        updateSettings { copy(boardSize = size) }
        val ready = synchronized(prefetched) { prefetched.remove(size) }
        if (ready != null) {
            _state.update { it.copy(size = size, game = GameState(Board(ready)), seconds = 0, hintsUsed = 0, hint = null, hintStage = HintStage.NONE, mode = GameMode.RANDOM, newAchievements = emptyList()) }
            persist()
            prefetch(size)
            return
        }
        _state.update { it.copy(size = size, game = null, seconds = 0, hintsUsed = 0, hint = null, hintStage = HintStage.NONE, mode = GameMode.RANDOM, newAchievements = emptyList()) }
        persist()
        generationJob = viewModelScope.launch(Dispatchers.Default) {
            val puzzle = generator.generate(size) { ensureActive() }
            _state.update {
                if (id == generationId) it.copy(game = GameState(Board(puzzle)), seconds = 0, hintsUsed = 0, hint = null, hintStage = HintStage.NONE, mode = GameMode.RANDOM) else it
            }
            persist()
            prefetch(size)
        }
    }

    /** Starts the shared daily puzzle: same board for everyone, seeded by the calendar day. */
    fun newDaily() {
        generationJob?.cancel()
        val id = ++generationId
        val day = DayKey.today()
        _state.update {
            it.copy(size = DailyPuzzle.SIZE, game = null, seconds = 0, hintsUsed = 0, hint = null, hintStage = HintStage.NONE, mode = GameMode.DAILY, newAchievements = emptyList())
        }
        persist()
        generationJob = viewModelScope.launch(Dispatchers.Default) {
            val puzzle = DailyPuzzle.puzzle(day)
            _state.update {
                if (id == generationId) it.copy(game = GameState(Board(puzzle)), seconds = 0, mode = GameMode.DAILY) else it
            }
            persist()
        }
    }

    /** Starts the weekly challenge: a larger board, seeded by the ISO week. */
    fun newWeekly() {
        generationJob?.cancel()
        val id = ++generationId
        val week = DayKey.week()
        _state.update {
            it.copy(size = DailyPuzzle.WEEKLY_SIZE, game = null, seconds = 0, hintsUsed = 0, hint = null, hintStage = HintStage.NONE, mode = GameMode.WEEKLY, newAchievements = emptyList())
        }
        persist()
        generationJob = viewModelScope.launch(Dispatchers.Default) {
            val puzzle = DailyPuzzle.weekly(week)
            _state.update {
                if (id == generationId) it.copy(game = GameState(Board(puzzle)), seconds = 0, mode = GameMode.WEEKLY) else it
            }
            persist()
        }
    }

    /** Replays a past daily puzzle (seeded by [day]); it does not affect the streak. */
    fun newArchive(day: Int) {
        generationJob?.cancel()
        val id = ++generationId
        _state.update {
            it.copy(size = DailyPuzzle.SIZE, game = null, seconds = 0, hintsUsed = 0, hint = null, hintStage = HintStage.NONE, mode = GameMode.ARCHIVE, newAchievements = emptyList())
        }
        persist()
        generationJob = viewModelScope.launch(Dispatchers.Default) {
            val puzzle = DailyPuzzle.puzzle(day)
            _state.update {
                if (id == generationId) it.copy(game = GameState(Board(puzzle)), seconds = 0, mode = GameMode.ARCHIVE) else it
            }
            persist()
        }
    }

    /** Pre-generates the next puzzle of the same size so "New Game" starts immediately. */
    private fun prefetch(size: Int) {
        if (prefetchJob?.isActive == true || synchronized(prefetched) { prefetched.containsKey(size) }) return
        prefetchJob = viewModelScope.launch(Dispatchers.Default) {
            val puzzle = PuzzleGenerator().generate(size) { ensureActive() }
            synchronized(prefetched) { prefetched.clear(); prefetched[size] = puzzle }
        }
    }

    /** Pause the timer while the app is not visible. */
    fun setPaused(value: Boolean) {
        paused = value
        if (value) persist()
    }

    /** Save the running game so it resumes on next open; finished games are discarded. */
    private fun persist() {
        val s = _state.value
        val game = s.game
        if (game != null && game.status == GameStatus.PLAYING) {
            gameStore.save(
                GameSerializer.serialize(
                    SavedGame(
                        game,
                        s.seconds,
                        s.queenMode,
                        s.hintsUsed,
                        s.mode,
                        s.hint,
                        s.hintStage == HintStage.DETAIL,
                    )
                )
            )
        } else {
            gameStore.clear()
        }
    }

    /** Tap: toggle X; a second quick tap on the same cell places a crown instead. */
    fun onCellTap(index: Int) {
        val t = now()
        val queenMode = _state.value.queenMode
        val double = !queenMode && index == lastTapIndex && t - lastTapAt <= DOUBLE_TAP_MS
        lastTapIndex = if (double) -1 else index
        lastTapAt = t
        updateGame {
            when {
                queenMode -> it.toggleQueen(index, rules(), t)
                double -> it.doubleTap(index, rules(), t)
                else -> it.tap(index, rules(), t)
            }
        }
    }

    fun onCellLongPress(index: Int) {
        lastTapIndex = -1
        updateGame { it.toggleQueen(index, rules(), now()) }
    }

    /**
     * Swipe: marks an empty row/column with X, clears a row/column that is already marked,
     * or toggles each touched cell when the swipe starts on a crown (free brush).
     */
    fun onCellsSwipe(indices: List<Int>) {
        lastTapIndex = -1
        updateGame { game ->
            val start = indices.firstOrNull() ?: return@updateGame game
            when (game.board[start]) {
                CellState.QUEEN -> game.toggleCells(indices, rules(), now())
                CellState.MARKED_X -> game.clearCells(indices, rules(), now())
                CellState.EMPTY -> game.markCells(indices, rules(), now())
            }
        }
    }

    fun undo() = updateGame { it.undo(rules(), now()) }

    /**
     * Hint button. First press highlights the region, row, or column; a second press on the same
     * board reveals the explanation and marks the affected cells. Any move clears the hint again.
     */
    fun requestHint() {
        val s = _state.value
        val game = s.game ?: return
        if (game.status != GameStatus.PLAYING) return
        if (s.hint == null) {
            val hint = HintAnalyzer.nextHint(game, s.settings.hintPreference) ?: return
            if (hint.isFree) {
                _state.update { it.copy(hint = hint, hintStage = HintStage.HIGHLIGHT) }
            } else {
                if (s.stats.tokens <= 0) return
                val stats = s.stats.spendToken()
                statsStore.save(stats)
                _state.update { it.copy(hint = hint, hintStage = HintStage.HIGHLIGHT, hintsUsed = it.hintsUsed + 1, stats = stats) }
            }
            persist()
        } else {
            _state.update {
                it.copy(hintStage = if (it.hintStage == HintStage.HIGHLIGHT) HintStage.DETAIL else HintStage.HIGHLIGHT)
            }
            persist()
        }
    }

    fun toggleQueenMode() {
        _state.update { it.copy(queenMode = !it.queenMode) }
        persist()
    }

    fun updateSettings(transform: Settings.() -> Settings) {
        val updated = _state.value.settings.transform()
        store.save(updated)
        _state.update { it.copy(settings = updated) }
    }

    private fun rules() = Rules(autoX = _state.value.settings.autoX)

    private fun now() = System.nanoTime() / 1_000_000

    private fun updateGame(transform: (GameState) -> GameState) {
        val s = _state.value
        val old = s.game ?: return
        val raw = transform(old)
        if (raw === old) return
        val zen = s.settings.zenMode
        // Zen mode: no hearts are lost and the game never ends in a loss.
        val new = if (zen && raw.status != GameStatus.WON) {
            raw.copy(hearts = GameState.MAX_HEARTS, status = GameStatus.PLAYING)
        } else {
            raw
        }
        // A real move narrows or clears the hint; bookkeeping does not.
        val moved = new.history !== old.history
        val hint = if (moved) s.hint?.afterMove(new.board) else s.hint
        _state.update {
            it.copy(
                game = new,
                hint = hint,
                hintStage = if (hint == null) HintStage.NONE else it.hintStage,
            )
        }
        persist()
        new.eventSince(old)?.let { _events.trySend(it) }
        // Zen games are not recorded, so they cannot be used to farm progress.
        if (!zen && old.status == GameStatus.PLAYING && new.status != GameStatus.PLAYING) {
            recordOutcome(new, s.seconds, s.hintsUsed, s.mode)
        }
    }

    /** Updates the local statistics once a game has finished. */
    private fun recordOutcome(game: GameState, seconds: Int, hintsUsed: Int, mode: GameMode) {
        val stats = _state.value.stats
        if (game.status == GameStatus.WON) {
            val noHints = hintsUsed == 0
            val perfect = game.hearts == GameState.MAX_HEARTS
            val updated = stats.recordWin(
                game.board.size, seconds, noHints, perfect, mode,
                DayKey.today(), DayKey.yesterday(), DayKey.week(),
            )
            val unlockedNow = Achievements.unlocked(updated) - Achievements.unlocked(stats)
            statsStore.save(updated)
            _state.update { it.copy(stats = updated, newAchievements = unlockedNow.toList()) }
        } else {
            val updated = stats.recordLoss(game.board.size)
            statsStore.save(updated)
            _state.update { it.copy(stats = updated, newAchievements = emptyList()) }
        }
    }

    private companion object {
        const val DOUBLE_TAP_MS = 300L
    }
}
