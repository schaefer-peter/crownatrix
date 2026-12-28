# Crownatrix

An Android app in the style of the **Queens** puzzle: on a color-coded board, crowns must be placed so that every row, every column, and every colored region contains exactly one crown, and no two crowns touch — not even diagonally.

The app is a native **Kotlin / Jetpack Compose** application with no network access. Puzzles are generated locally on the device, and the current game is preserved when the app is closed.

## Screenshots

<table>
  <tr>
    <td><img src="docs/screenshots/gameplay.png" width="200" alt="Gameplay"></td>
    <td><img src="docs/screenshots/new-game.png" width="200" alt="New game dialog"></td>
    <td><img src="docs/screenshots/settings.png" width="200" alt="Settings"></td>
    <td><img src="docs/screenshots/statistics.png" width="200" alt="Statistics"></td>
  </tr>
  <tr>
    <td align="center">Gameplay</td>
    <td align="center">New game</td>
    <td align="center">Settings</td>
    <td align="center">Statistics</td>
  </tr>
</table>

## Features

- **Puzzle generator** with a unique solution for board sizes from 6×6 to 10×10 (default: 8×8)
- **Lives system**: three hearts; a crown that is not part of the solution is highlighted in red and immediately costs a heart
- **Controls** via tap, double tap, long press, and swipe
- **Undo** for entire moves (including automatically placed X marks), without refunding hearts
- **Two-stage hints**: a hint button first highlights the relevant region, row, or column, then reveals the reasoning and marks the affected cells without playing the move; hints used are counted per game. Hints explain the pattern, distinguish cause and affected units by colour, hatching and dashed borders, stay active while partially followed, and survive app restarts
- **Daily puzzle** with a day-streak counter and a statistics screen (a 12-week heatmap, best times and per-size records)
- **Zen mode** (no timer, no hearts, not counted), a **weekly challenge** (a seeded 10×10) and an **archive** to replay past dailies
- **Stars and achievements**: up to three stars per solve (fewer for hints or lost hearts) and unlockable achievements
- **Hint tokens**: earn tokens by solving puzzles (more for a clean solve) and spend them on hints; correction hints for mistakes are free
- **Levels and cosmetic board styles**: solves earn XP towards levels that unlock alternative board colour styles
- **Share a spoiler-free result** (time, stars, hearts, streak) through the system share sheet
- **Puzzle prefetching** so "New Game" starts almost instantly
- **Settings**: theme (System/Light/Dark), haptic feedback, automatic X, hint preference (balanced / crowns first / X marks first), board size for new games, and an About section with the app version
- **Automatic saving** of the running game (board, hearts, move history, time, mode, hints used, active hint and stage) in `SharedPreferences`
- **Timer** that pauses while the app is not visible
- **Portrait and landscape** layouts
- **English and German** interface that follows the system language
- **Haptic and sound feedback** for game events (marking, crown, conflict, mistake, win, loss), both optional
- **Win celebration** with a diagonal wave of light and a burst of confetti
- **Region color bar** above the board showing every region color with numbers matching the hints, which regions already hold a crown, and which regions the active hint refers to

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
| Swipe along a row/column | Marks all swept empty cells with X as a single move; swipe the same line again to clear it |
| Swipe starting on a crown | Toggles every cell the finger passes over, to mark or clear the area around a crown |
| Mode button | Switches between X mode and crown mode (tapping then places crowns) |
| "Undo" | Reverts the last move including automatic X marks |

### Modes and options

- **Mistakes:** Any crown that is not part of the solution is highlighted in red and immediately costs a heart. Rule conflicts are highlighted in red as well. At most one heart is lost per move, and hearts already lost are never refunded.
- **Automatic X:** When a crown is placed without a conflict, its row, column, region, and the eight neighboring cells are automatically marked with X.

## Technical overview

- **Language:** Kotlin 2.2
- **UI:** Jetpack Compose with Material 3; a custom `Canvas` board and a brand palette derived from the app icon
- **Architecture:** Immutable game logic (`engine`) separated from UI and Android integration; `PuzzleViewModel` holds the state as a `StateFlow`
- **Minimum SDK:** 24, **compile/target SDK:** 37
- **Build:** Gradle wrapper (AGP 9.5), versions centralized in `gradle/libs.versions.toml`

### Project structure

```
app/src/main/java/de/schaefer/crownatrix/
├── MainActivity.kt          Entry point, theme, haptics integration
├── PuzzleViewModel.kt       State, timer, generation, persistence, input handling
├── Settings.kt              Settings and game storage (SharedPreferences)
├── engine/
│   ├── Models.kt            Puzzle, board, cell states, conflict rules
│   ├── GameState.kt         Move logic, hearts, undo, mistakes, status
│   ├── Generator.kt         Random puzzle generation with uniqueness repair
│   ├── Solver.kt            Backtracking solver (bitmasks)
│   ├── Hint.kt              Hint analyzer (inconsistency, single candidate, elimination, fallback)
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

### Hints

The hint button is deliberately fair: it never plays the move for you. `HintAnalyzer` looks for the next followable step in this order:

1. **Consistency** – a crown that is not part of the solution or an X mark on a solution cell is reported first, since the board cannot be completed in that state. It points directly at the offending crown or X mark.
2. **Local inconsistency** – if a region, row, or column can no longer hold a crown at all, the hint warns about that unit.
3. **Single candidate** – a region, row, or column has exactly one free, conflict-free cell left, so that cell must hold the crown.
4. **Elimination** – all possible cells of a region lie in one row or column (or, conversely, all possible cells of a row or column lie in one region), so the remaining cells of that line (or region) can be crossed out. The source units and affected units are highlighted in different colours, with hatching and dashed borders for accessibility.
5. **Pair and triple elimination** – two or three regions are confined to the same number of rows or columns (or rows/columns are confined to the same number of regions or columns/rows), so the remaining cells in those lines (or regions) can be crossed out.
6. **Blocking elimination** – a candidate crown whose placement would leave another region, row, or column without any candidate (including diagonal touching) is ruled out.
7. **Contradiction elimination** – a candidate crown is tested by propagating forced crowns and checking the board with the solver; if the assumption makes the puzzle unsolvable, that cell is marked with X instead of revealing a solution crown directly.
8. **Solution hint** – if no logical pattern applies, an unsolved cell from the unique solution is revealed. This is a spoiler, not a deduction, and the app labels it explicitly.

Every deduction is checked against the puzzle's unique solution before it is shown. Among equally strong patterns the one with the fewest target cells is chosen, then the one closest to existing marks. The hint preference setting can favour crown or X-mark hints when both are available.

The button works in two stages, and tapping the hint banner also toggles between them: the first step highlights the relevant regions, rows, or columns together with a short prompt; the second reveals the explanation (which names the pattern, units, and cells involved) and marks the affected cells. A legend identifies cause and affected units, with solid versus dashed outlines and different fills so colour is not the only distinction. Multi-cell hints stay active and narrow down as the player follows them, so marking only some of the X cells does not consume another hint token. An unrelated move clears the hint. Correction hints for wrong crowns or wrong X marks are free, display a free badge, and do not count as hints used. The number of hints used is counted per game and shown on the win screen ("Without hints" or "Hints used: N").

### Persistence

Settings and the running game are stored exclusively locally in `SharedPreferences`. Saved games are versioned (`v1`) and fully validated when loaded (including unique solution, valid cells, move history, and any active hint); on any error the app starts with a new puzzle. Finished games are discarded.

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

Built APKs are named after the app: a release build lands at `app/build/outputs/apk/release/Crownatrix-release.apk`, and releases are published as `Crownatrix-<version>.apk`.

### Releases

Pushing to `main` runs the **Build and release** workflow (`.github/workflows/release.yml`). It runs the unit tests, builds the release APK, and publishes it as a GitHub Release. The version is derived from the workflow run number (`1.0.<run>`, with `versionCode = <run>`), so it increments automatically; the APK is also attached to the run as a workflow artifact. The build reads the version from Gradle properties (`-PversionCode` / `-PversionName`) and falls back to `1` / `1.0` when they are absent. Release notes are generated automatically from the merged pull requests since the previous release and grouped by label using `.github/release.yml`.

Pull requests run the **CI** workflow (`.github/workflows/ci.yml`), which builds and tests the app. The `main` branch is protected, so changes go through a pull request that has to pass this check; direct pushes to `main` are blocked.

Releases are signed with a **fixed signing key** (stored in the repository secrets), so a new build installs over the previous one and keeps the app data (streak, settings, statistics).

## Tests

The engine is covered by unit tests under `app/src/test/.../engine/`:

- `GameStateTest` – moves, undo, hearts, mistakes, win/loss
- `GeneratorTest` – generated puzzles are valid and uniquely solvable
- `SolverTest` – solution counting and uniqueness checks
- `HintAnalyzerTest` – single-candidate, single- and pair-elimination, inconsistency warning, and fallback hints, plus a property test that hints never contradict the solution
- `GameSerializerTest` – serialization/deserialization and rejection of invalid data

## License

Released under the [MIT License](LICENSE).
