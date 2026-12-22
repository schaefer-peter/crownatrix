# Mein Puzzle

Eine Android-App im Stil des Rätsels **Queens**: Auf einem farbig unterteilten Spielfeld müssen Kronen so platziert werden, dass jede Zeile, jede Spalte und jede Farbregion genau eine Krone enthält und sich keine zwei Kronen berühren – auch nicht diagonal.

Die App ist eine native **Kotlin-/Jetpack-Compose**-Anwendung ohne Netzwerkzugriff. Rätsel werden lokal auf dem Gerät erzeugt und das laufende Spiel bleibt beim Schließen der App erhalten.

## Funktionen

- **Rätselgenerator** mit eindeutiger Lösung für Brettgrößen von 6×6 bis 10×10 (Standard: 8×8)
- **Lebenssystem**: drei Herzen; Regelkonflikte werden rot markiert und kosten nach einer kurzen Schonfrist (1,5 s) ein Herz
- **Bedienung** per Tippen, Doppeltippen, langem Druck und Wischen
- **Undo** für ganze Züge (inklusive automatisch gesetzter X), ohne Herz-Erstattung
- **Rätsel-Vorabgenerierung**, damit „Neues Spiel“ nahezu sofort startet
- **Einstellungen**: Theme (System/Hell/Dunkel), haptisches Feedback, automatisches X, strenger Modus sowie Brettgröße für neue Spiele
- **Automatisches Speichern** des laufenden Spiels (Spielfeld, Herzen, Zug-Historie, Zeit, Modus) in `SharedPreferences`
- **Timer**, der pausiert, solange die App nicht sichtbar ist
- **Hoch- und Querformat** mit angepasstem Layout
- **Haptik-Feedback** zu Spielereignissen (Markieren, Krone, Konflikt, Fehler, Sieg, Niederlage)
- **Gewinn-Animation** als diagonale Lichtwelle über das Feld

## Spielregeln

- Jede Zeile enthält genau eine Krone.
- Jede Spalte enthält genau eine Krone.
- Jede Farbregion enthält genau eine Krone.
- Kronen dürfen sich nicht berühren, auch nicht diagonal.

### Bedienung

| Geste | Wirkung |
| --- | --- |
| Tippen | Leeres Feld ↔ X (eine vorhandene Krone wird entfernt) |
| Zweiter schneller Tipp auf dieselbe Zelle | Ersetzt den ersten Zug und setzt stattdessen eine Krone |
| Langer Druck | Krone setzen bzw. entfernen |
| Wischen über Zeile/Spalte | Alle überstrichenen leeren Felder werden als ein Zug mit X markiert |
| Modus-Schaltfläche | Wechselt zwischen X-Modus und Kronen-Modus (Tippen setzt dann Kronen) |
| „Rückgängig“ | Macht den letzten Zug samt automatischer X rückgängig |

### Spielmodi und Optionen

- **Fairer Modus (Standard):** Ein neuer Regelkonflikt kostet erst nach der Schonfrist von 1,5 Sekunden ein Herz – wer die Krone rechtzeitig verschiebt oder den Zug zurücknimmt, verliert kein Herz. Bereits abgezogene Herzen werden nicht erstattet. Pro Zug wird höchstens ein Herz abgezogen.
- **Strenger Modus:** Jede Krone, die nicht zur Lösung gehört, kostet sofort ein Herz; zusätzlich werden solche Kronen rot markiert.
- **Automatisch X setzen:** Wird eine Krone ohne Konflikt gesetzt, werden Zeile, Spalte, Region und die acht Nachbarfelder automatisch mit X belegt.

## Technischer Aufbau

- **Sprache:** Kotlin 2.2
- **UI:** Jetpack Compose mit Material 3, eigenes `Canvas`-Spielfeld
- **Architektur:** Unveränderliche Spiellogik (`engine`) getrennt von UI und Android-Anbindung; `PuzzleViewModel` hält den Zustand als `StateFlow`
- **Mindest-SDK:** 24, **Compile-/Target-SDK:** 37
- **Build:** Gradle Wrapper (AGP 9.5), Versionen zentral in `gradle/libs.versions.toml`

### Projektstruktur

```
app/src/main/java/com/example/meinpuzzle/
├── MainActivity.kt          Einstiegspunkt, Theme, Haptik-Anbindung
├── PuzzleViewModel.kt       Zustand, Timer, Generierung, Persistenz, Eingabe-Logik
├── Settings.kt              Settings- und Spielspeicher (SharedPreferences)
├── engine/
│   ├── Models.kt            Puzzle, Board, Zellzustände, Konfliktregeln
│   ├── GameState.kt         Zuglogik, Herzen, Undo, Konflikt-Schonfrist, Status
│   ├── Generator.kt         Zufällige Rätselerzeugung mit Eindeutigkeitsreparatur
│   ├── Solver.kt            Backtracking-Solver (Bitmasken)
│   └── GameSerializer.kt    Versionierte Text-Serialisierung des Spielstands
└── ui/
    ├── GameScreen.kt        Layout, HUD, Dialoge, Einstellungen, Regeln
    ├── BoardView.kt         Canvas-Spielfeld, Gestenerkennung, Animationen
    └── theme/               Farben, Typografie, Theme inkl. Spielfeld-Palette
```

### Rätselgenerierung

1. Eine gültige Kronenplatzierung wird zufällig gewürfelt.
2. Um die Kronen herum wachsen per Zufall `N` zusammenhängende Farbregionen.
3. Der `Solver` prüft die Eindeutigkeit der Lösung. Bei Mehrdeutigkeit werden Randzellen der Alternativlösung in benachbarte Regionen umgehängt, wobei die Zusammenhangseigenschaft erhalten bleibt (bis zu 50 Reparaturversuche, danach neuer Versuch).

### Persistenz

Einstellungen und das laufende Spiel werden ausschließlich lokal in `SharedPreferences` gespeichert. Gespeicherte Spiele sind versioniert (`v1`) und werden beim Laden vollständig validiert (u. a. eindeutige Lösung, gültige Felder und Zug-Historie); bei Fehlern startet die App mit einem neuen Rätsel. Beendete Spiele werden verworfen.

## Bauen und Ausführen

Voraussetzungen: Android Studio mit Android SDK (API 37) und ein JDK, das den Gradle-Wrapper ausführen kann. Der SDK-Pfad wird in der lokalen, nicht versionierten `local.properties` gesetzt.

```bash
# Debug-APK bauen
./gradlew assembleDebug

# Unit-Tests der Spiellogik ausführen
./gradlew test

# Instrumentierte Tests auf einem Gerät/Emulator
./gradlew connectedAndroidTest
```

Alternativ lässt sich das Projekt in Android Studio öffnen und über die Run-Konfiguration auf einem Gerät oder Emulator starten.

## Tests

Die Engine ist durch Unit-Tests unter `app/src/test/.../engine/` abgedeckt:

- `GameStateTest` – Züge, Undo, Herzen, Schonfrist, strenge/faire Regeln, Sieg/Niederlage
- `GeneratorTest` – erzeugte Rätsel sind gültig und eindeutig lösbar
- `SolverTest` – Lösungszählung und Eindeutigkeitsprüfung
- `GameSerializerTest` – Serialisieren/Deserialisieren und Ablehnung ungültiger Daten
