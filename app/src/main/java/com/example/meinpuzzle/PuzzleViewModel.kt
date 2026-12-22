package com.example.meinpuzzle

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.meinpuzzle.engine.Board
import com.example.meinpuzzle.engine.GameEvent
import com.example.meinpuzzle.engine.GameSerializer
import com.example.meinpuzzle.engine.SavedGame
import com.example.meinpuzzle.engine.GameState
import com.example.meinpuzzle.engine.GameStatus
import com.example.meinpuzzle.engine.Rules
import com.example.meinpuzzle.engine.Puzzle
import com.example.meinpuzzle.engine.PuzzleGenerator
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

data class UiState(
    val size: Int = Puzzle.DEFAULT_SIZE,
    /** null, solange ein Rätsel generiert wird. */
    val game: GameState? = null,
    val seconds: Int = 0,
    val queenMode: Boolean = false,
    val settings: Settings = Settings(),
)

class PuzzleViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SettingsStore(application)
    private val gameStore = GameStore(application)
    private val generator = PuzzleGenerator()
    private val initialSettings = store.load()
    private val _state = MutableStateFlow(UiState(size = initialSettings.boardSize, settings = initialSettings))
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
            )
            if (restored.game.pending.isNotEmpty()) scheduleSettle()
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
            _state.update { it.copy(size = size, game = GameState(Board(ready)), seconds = 0) }
            persist()
            prefetch(size)
            return
        }
        _state.update { it.copy(size = size, game = null, seconds = 0) }
        persist()
        generationJob = viewModelScope.launch(Dispatchers.Default) {
            val puzzle = generator.generate(size) { ensureActive() }
            _state.update {
                if (id == generationId) it.copy(game = GameState(Board(puzzle)), seconds = 0) else it
            }
            persist()
            prefetch(size)
        }
    }

    /** Erzeugt das nächste Rätsel gleicher Größe vorab, damit „Neues Spiel“ sofort startet. */
    private fun prefetch(size: Int) {
        if (prefetchJob?.isActive == true || synchronized(prefetched) { prefetched.containsKey(size) }) return
        prefetchJob = viewModelScope.launch(Dispatchers.Default) {
            val puzzle = PuzzleGenerator().generate(size) { ensureActive() }
            synchronized(prefetched) { prefetched.clear(); prefetched[size] = puzzle }
        }
    }

    /** Timer pausieren, solange die App nicht sichtbar ist. */
    fun setPaused(value: Boolean) {
        paused = value
        if (value) persist()
    }

    /** Offenes Spiel speichern, damit es beim nächsten Öffnen fortgesetzt wird; beendete Spiele werden verworfen. */
    private fun persist() {
        val s = _state.value
        val game = s.game
        if (game != null && game.status == GameStatus.PLAYING) {
            gameStore.save(GameSerializer.serialize(SavedGame(game, s.seconds, s.queenMode)))
        } else {
            gameStore.clear()
        }
    }

    /** Tippen: X umschalten; ein zweiter schneller Tipp auf dieselbe Zelle setzt stattdessen eine Figur. */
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

    /** Wischen entlang einer Zeile/Spalte: alle überstrichenen leeren Zellen werden mit X markiert (ein Undo-Schritt). */
    fun onCellsSwipe(indices: List<Int>) {
        lastTapIndex = -1
        updateGame { it.markCells(indices, rules(), now()) }
    }

    fun undo() = updateGame { it.undo(rules(), now()) }

    fun toggleQueenMode() {
        _state.update { it.copy(queenMode = !it.queenMode) }
        persist()
    }

    fun updateSettings(transform: Settings.() -> Settings) {
        val updated = _state.value.settings.transform()
        store.save(updated)
        _state.update { it.copy(settings = updated) }
    }

    private fun rules() = _state.value.settings.let { Rules(autoX = it.autoX, strict = it.strictMode) }

    private fun now() = System.nanoTime() / 1_000_000

    private fun updateGame(transform: (GameState) -> GameState) {
        val old = _state.value.game ?: return
        val new = transform(old)
        if (new === old) return
        _state.update { it.copy(game = new) }
        persist()
        new.eventSince(old)?.let { _events.trySend(it) }
        if ((new.pending.keys - old.pending.keys).isNotEmpty()) scheduleSettle()
    }

    /** Nach der Schonfrist werden noch bestehende neue Konflikte mit einem Herz bestraft. */
    private fun scheduleSettle() {
        viewModelScope.launch {
            delay(GameState.GRACE_MS + 50)
            updateGame { it.settleConflicts(now()) }
        }
    }

    private companion object {
        const val DOUBLE_TAP_MS = 300L
    }
}
