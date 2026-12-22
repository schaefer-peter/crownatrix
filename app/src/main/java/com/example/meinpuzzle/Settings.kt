package com.example.meinpuzzle

import android.content.Context
import com.example.meinpuzzle.engine.Puzzle

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val haptics: Boolean = true,
    val autoX: Boolean = false,
    val strictMode: Boolean = false,
    val boardSize: Int = Puzzle.DEFAULT_SIZE,
)

/** Lokale Speicherung per SharedPreferences (kein Netzwerk, keine Cloud). */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load(): Settings = Settings(
        themeMode = ThemeMode.entries.firstOrNull { it.name == prefs.getString(KEY_THEME, null) } ?: ThemeMode.SYSTEM,
        haptics = prefs.getBoolean(KEY_HAPTICS, true),
        autoX = prefs.getBoolean(KEY_AUTO_X, false),
        strictMode = prefs.getBoolean(KEY_STRICT, false),
        boardSize = prefs.getInt(KEY_SIZE, Puzzle.DEFAULT_SIZE).coerceIn(Puzzle.SIZE_RANGE),
    )

    fun save(settings: Settings) {
        prefs.edit()
            .putString(KEY_THEME, settings.themeMode.name)
            .putBoolean(KEY_HAPTICS, settings.haptics)
            .putBoolean(KEY_AUTO_X, settings.autoX)
            .putBoolean(KEY_STRICT, settings.strictMode)
            .putInt(KEY_SIZE, settings.boardSize)
            .apply()
    }

    private companion object {
        const val KEY_THEME = "theme"
        const val KEY_HAPTICS = "haptics"
        const val KEY_AUTO_X = "auto_x"
        const val KEY_STRICT = "strict_mode"
        const val KEY_SIZE = "size"
    }
}

/** Speichert das laufende Spiel lokal (SharedPreferences); leer, wenn kein offenes Puzzle existiert. */
class GameStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("game", Context.MODE_PRIVATE)

    fun load(): String? = prefs.getString(KEY_GAME, null)
    fun save(serialized: String) = prefs.edit().putString(KEY_GAME, serialized).apply()
    fun clear() = prefs.edit().remove(KEY_GAME).apply()

    private companion object {
        const val KEY_GAME = "current_game"
    }
}
