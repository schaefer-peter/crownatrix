package de.schaefer.crownatrix

import android.content.Context
import de.schaefer.crownatrix.engine.GameMode
import de.schaefer.crownatrix.engine.GameState
import de.schaefer.crownatrix.engine.Puzzle

/** Per-board-size statistics. */
data class SizeStats(
    val solved: Int = 0,
    val lost: Int = 0,
    val noHintSolved: Int = 0,
    val bestSeconds: Int? = null,
)

/** Stars earned for a solved puzzle: 3 without help, minus one for a hint and one for a lost heart. */
fun earnedStars(noHints: Boolean, perfect: Boolean): Int =
    3 - (if (noHints) 0 else 1) - (if (perfect) 0 else 1)

/** Local player statistics: totals, per-size results, stars and the daily streak. */
data class Stats(
    val totalSolved: Int = 0,
    val totalLost: Int = 0,
    val totalStars: Int = 0,
    val perfectSolved: Int = 0,
    /** Experience earned; the player level is derived from it. */
    val xp: Int = 0,
    /** Hint tokens: earned by winning, spent on hints. */
    val tokens: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val lastDailyDay: Int = 0,
    /** Week key (`yyyyWW`) of the last solved weekly challenge. */
    val lastWeeklyWeek: Int = 0,
    val solvedDays: Set<Int> = emptySet(),
    val bySize: Map<Int, SizeStats> = emptyMap(),
) {
    fun size(size: Int): SizeStats = bySize[size] ?: SizeStats()

    /** Player level, derived from experience. */
    val level: Int get() = 1 + xp / XP_PER_LEVEL

    /** Progress towards the next level, 0f..1f. */
    val levelProgress: Float get() = (xp % XP_PER_LEVEL) / XP_PER_LEVEL.toFloat()

    /** Whether a cosmetic board style has been unlocked at the current level. */
    fun isUnlocked(style: BoardStyle): Boolean = level >= style.unlockLevel

    /** Records a win. [today]/[yesterday]/[week] are day/week keys used for streak and weekly tracking. */
    fun recordWin(
        size: Int,
        seconds: Int,
        noHints: Boolean,
        perfect: Boolean,
        mode: GameMode,
        today: Int,
        yesterday: Int,
        week: Int,
    ): Stats {
        val s = size(size)
        val updated = s.copy(
            solved = s.solved + 1,
            noHintSolved = s.noHintSolved + if (noHints) 1 else 0,
            bestSeconds = minOf(s.bestSeconds ?: seconds, seconds),
        )
        val daily = mode == GameMode.DAILY
        val streak = when {
            !daily || lastDailyDay == today -> currentStreak
            lastDailyDay == yesterday -> currentStreak + 1
            else -> 1
        }
        val stars = earnedStars(noHints, perfect)
        return copy(
            totalSolved = totalSolved + 1,
            totalStars = totalStars + stars,
            xp = xp + stars * XP_PER_STAR,
            perfectSolved = perfectSolved + if (perfect) 1 else 0,
            tokens = (tokens + 1 + if (noHints) 1 else 0).coerceAtMost(MAX_TOKENS),
            bySize = bySize + (size to updated),
            currentStreak = streak,
            bestStreak = maxOf(bestStreak, streak),
            lastDailyDay = if (daily) today else lastDailyDay,
            lastWeeklyWeek = if (mode == GameMode.WEEKLY) week else lastWeeklyWeek,
            solvedDays = if (daily) solvedDays + today else solvedDays,
        )
    }

    fun recordLoss(size: Int): Stats {
        val s = size(size)
        return copy(totalLost = totalLost + 1, bySize = bySize + (size to s.copy(lost = s.lost + 1)))
    }

    /** Spends one hint token (never below zero). */
    fun spendToken(): Stats = copy(tokens = (tokens - 1).coerceAtLeast(0))

    companion object {
        const val MAX_TOKENS = 9
        const val START_TOKENS = 3
        const val XP_PER_LEVEL = 100
        const val XP_PER_STAR = 10
    }
}

/** Stores [Stats] locally in SharedPreferences (no network, no cloud). */
class StatsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("stats", Context.MODE_PRIVATE)

    fun load(): Stats {
        val bySize = Puzzle.SIZE_RANGE.associateWith { size ->
            SizeStats(
                solved = prefs.getInt("solved_$size", 0),
                lost = prefs.getInt("lost_$size", 0),
                noHintSolved = prefs.getInt("nohint_$size", 0),
                bestSeconds = prefs.getInt("best_$size", 0).takeIf { it > 0 },
            )
        }.filterValues { it != SizeStats() }
        return Stats(
            totalSolved = prefs.getInt("total_solved", 0),
            totalLost = prefs.getInt("total_lost", 0),
            totalStars = prefs.getInt("total_stars", 0),
            perfectSolved = prefs.getInt("perfect_solved", 0),
            xp = prefs.getInt("xp", 0),
            tokens = prefs.getInt("tokens", Stats.START_TOKENS),
            currentStreak = prefs.getInt("streak_current", 0),
            bestStreak = prefs.getInt("streak_best", 0),
            lastDailyDay = prefs.getInt("last_daily", 0),
            lastWeeklyWeek = prefs.getInt("last_weekly", 0),
            solvedDays = prefs.getString("days", "").orEmpty().split(",")
                .mapNotNull { it.trim().toIntOrNull() }.toSet(),
            bySize = bySize,
        )
    }

    fun save(stats: Stats) {
        prefs.edit().apply {
            putInt("total_solved", stats.totalSolved)
            putInt("total_lost", stats.totalLost)
            putInt("total_stars", stats.totalStars)
            putInt("perfect_solved", stats.perfectSolved)
            putInt("xp", stats.xp)
            putInt("tokens", stats.tokens)
            putInt("streak_current", stats.currentStreak)
            putInt("streak_best", stats.bestStreak)
            putInt("last_daily", stats.lastDailyDay)
            putInt("last_weekly", stats.lastWeeklyWeek)
            putString("days", stats.solvedDays.sorted().joinToString(","))
            for (size in Puzzle.SIZE_RANGE) {
                val s = stats.bySize[size] ?: SizeStats()
                putInt("solved_$size", s.solved)
                putInt("lost_$size", s.lost)
                putInt("nohint_$size", s.noHintSolved)
                putInt("best_$size", s.bestSeconds ?: 0)
            }
        }.apply()
    }
}
