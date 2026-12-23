package de.schaefer.crownatrix

import android.content.Context
import de.schaefer.crownatrix.engine.Puzzle

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Board color style; [unlockLevel] is the player level required to use it. */
enum class BoardStyle(val unlockLevel: Int) {
    CLASSIC(1),
    MONO(1),
    PASTEL(3),
    VIVID(6),
}

/** Sound set used for the effects. */
enum class SoundTheme { SOFT, BRIGHT, MINIMAL }

data class Settings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val haptics: Boolean = true,
    val autoX: Boolean = false,
    val strictMode: Boolean = true,
    val boardSize: Int = Puzzle.DEFAULT_SIZE,
    val boardStyle: BoardStyle = BoardStyle.CLASSIC,
    val zenMode: Boolean = false,
    val sound: Boolean = true,
    val soundTheme: SoundTheme = SoundTheme.SOFT,
)

/** Local storage via SharedPreferences (no network, no cloud). */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load(): Settings {
        // Strict mode became the default: flip existing installs over once.
        val migrated = prefs.getBoolean(KEY_STRICT_MIGRATED, false)
        if (!migrated) {
            prefs.edit().putBoolean(KEY_STRICT, true).putBoolean(KEY_STRICT_MIGRATED, true).apply()
        }
        return Settings(
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs.getString(KEY_THEME, null) } ?: ThemeMode.SYSTEM,
            haptics = prefs.getBoolean(KEY_HAPTICS, true),
            autoX = prefs.getBoolean(KEY_AUTO_X, false),
            strictMode = if (migrated) prefs.getBoolean(KEY_STRICT, true) else true,
            boardSize = prefs.getInt(KEY_SIZE, Puzzle.DEFAULT_SIZE).coerceIn(Puzzle.SIZE_RANGE),
            boardStyle = BoardStyle.entries.firstOrNull { it.name == prefs.getString(KEY_STYLE, null) } ?: BoardStyle.CLASSIC,
            zenMode = prefs.getBoolean(KEY_ZEN, false),
            sound = prefs.getBoolean(KEY_SOUND, true),
            soundTheme = SoundTheme.entries.firstOrNull { it.name == prefs.getString(KEY_SOUND_THEME, null) } ?: SoundTheme.SOFT,
        )
    }

    fun save(settings: Settings) {
        prefs.edit()
            .putString(KEY_THEME, settings.themeMode.name)
            .putBoolean(KEY_HAPTICS, settings.haptics)
            .putBoolean(KEY_AUTO_X, settings.autoX)
            .putBoolean(KEY_STRICT, settings.strictMode)
            .putInt(KEY_SIZE, settings.boardSize)
            .putString(KEY_STYLE, settings.boardStyle.name)
            .putBoolean(KEY_ZEN, settings.zenMode)
            .putBoolean(KEY_SOUND, settings.sound)
            .putString(KEY_SOUND_THEME, settings.soundTheme.name)
            .apply()
    }

    private companion object {
        const val KEY_THEME = "theme"
        const val KEY_HAPTICS = "haptics"
        const val KEY_AUTO_X = "auto_x"
        const val KEY_STRICT = "strict_mode"
        const val KEY_STRICT_MIGRATED = "strict_default_migrated"
        const val KEY_SIZE = "size"
        const val KEY_STYLE = "board_style"
        const val KEY_ZEN = "zen_mode"
        const val KEY_SOUND = "sound"
        const val KEY_SOUND_THEME = "sound_theme"
    }
}

/** Stores the running game locally (SharedPreferences); empty if no unfinished puzzle exists. */
class GameStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("game", Context.MODE_PRIVATE)

    fun load(): String? = prefs.getString(KEY_GAME, null)
    fun save(serialized: String) = prefs.edit().putString(KEY_GAME, serialized).apply()
    fun clear() = prefs.edit().remove(KEY_GAME).apply()

    private companion object {
        const val KEY_GAME = "current_game"
    }
}
