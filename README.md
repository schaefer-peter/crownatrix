# Mein Puzzle

An Android app in the style of the **Queens** puzzle: on a color-coded board, crowns must be placed so that every row, every column, and every colored region contains exactly one crown, and no two crowns touch — not even diagonally.

The app is a native **Kotlin / Jetpack Compose** application with no network access. Puzzles are generated locally on the device, and the current game is preserved when the app is closed.

## Features

- **Puzzle generator** with a unique solution for board sizes from 6×6 to 10×10 (default: 8×8)
- **Lives system**: three hearts; rule conflicts are highlighted in red and cost a heart after a short grace period (1.5 s)
- **Controls** via tap, double tap, long press, and swipe
- **Undo** for entire moves (including automatically placed X marks), without refunding hearts
- **Puzzle prefetching** so "New Game" starts almost instantly
- **Settings**: theme (System/Light/Dark), haptic feedback, automatic X, strict mode, and board size for new games
- **Automatic saving** of the running game (board, hearts, move history, time, mode) in `SharedPreferences`
- **Timer** that pauses while the app is not visible
- **Portrait and landscape** layouts
- **Haptic feedback** for game events (marking, crown, conflict, mistake, win, loss)
- **Win animation** as a diagonal wave of light across the board

## Rules

- Every row contains exactly one crown.
- Every column contains exactly one crown.
- Every colored region contains exactly one crown.
- Crowns must not touch, including diagonally.

### Controls

| Gesture | Effect |
| --- | --- |
| Tap | Empty cell ↔ X (an existing crown is removed) |
| Second quick tap on the same cell | Replaces the first tap and places a crown instead |
| Long press | Place or remove a crown |
| Swipe along a row/column | Marks all swept empty cells with X as a single move |
| Mode button | Switches between X mode and crown mode (tapping then places crowns) |
| "Undo" | Reverts the last move including automatic X marks |

### Modes and options

- **Fair mode (default):** A new rule conflict costs a heart only after the 1.5-second grace period — moving the crown or undoing the move in time costs nothing. Hearts already lost are never refunded. At most one heart is lost per move.
- **Strict mode:** Any crown that is not part of the solution immediately costs a heart; such crowns are also highlighted in red.
- **Automatic X:** When a crown is placed without a conflict, its row, column, region, and the eight neighboring cells are automatically marked with X.

## Technical overview

- **Language:** Kotlin 2.2
- **UI:** Jetpack Compose with Material 3, custom `Canvas` board
- **Architecture:** Immutable game logic (`engine`) separated from UI and Android integration; `PuzzleViewModel` holds the state as a `StateFlow`
- **Minimum SDK:** 24, **compile/target SDK:** 37
- **Build:** Gradle wrapper (AGP 9.5), versions centralized in `gradle/libs.versions.toml`

### Project structure

```
app/src/main/java/com/example/meinpuzzle/
├── MainActivity.kt          Entry point, theme, haptics integration
├── PuzzleViewModel.kt       State, timer, generation, persistence, input handling
├── Settings.kt              Settings and game storage (SharedPreferences)
├── engine/
│   ├── Models.kt            Puzzle, board, cell states, conflict rules
│   ├── GameState.kt         Move logic, hearts, undo, conflict grace period, status
│   ├── Generator.kt         Random puzzle generation with uniqueness repair
│   ├── Solver.kt            Backtracking solver (bitmasks)
│   └── GameSerializer.kt    Versioned text serialization of the game state
└── ui/
    ├── GameScreen.kt        Layout, HUD, dialogs, settings, rules
    ├── BoardView.kt         Canvas board, gesture detection, animations
    └── theme/               Colors, typography, theme including board palette
```

### Puzzle generation

1. A valid crown placement is rolled at random.
2. `N` connected colored regions grow randomly around the crowns.
3. The `Solver` checks that the solution is unique. If it is ambiguous, border cells of the alternative solution are moved into neighboring regions while preserving connectivity (up to 50 repair attempts, then a fresh attempt).

### Persistence

Settings and the running game are stored exclusively locally in `SharedPreferences`. Saved games are versioned (`v1`) and fully validated when loaded (including unique solution, valid cells, and move history); on any error the app starts with a new puzzle. Finished games are discarded.

## Build and run

Prerequisites: Android Studio with the Android SDK (API 37) and a JDK capable of running the Gradle wrapper. The SDK path is set in the local, untracked `local.properties`.

```bash
# Build debug APK
./gradlew assembleDebug

# Run game logic unit tests
./gradlew test

# Run instrumented tests on a device/emulator
./gradlew connectedAndroidTest
```

Alternatively, open the project in Android Studio and start it via the run configuration on a device or emulator.

## Tests

The engine is covered by unit tests under `app/src/test/.../engine/`:

- `GameStateTest` – moves, undo, hearts, grace period, strict/fair rules, win/loss
- `GeneratorTest` – generated puzzles are valid and uniquely solvable
- `SolverTest` – solution counting and uniqueness checks
- `GameSerializerTest` – serialization/deserialization and rejection of invalid data
