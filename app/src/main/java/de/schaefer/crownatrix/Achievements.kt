package de.schaefer.crownatrix

/** A goal the player can reach. Whether it is unlocked is derived from [Stats]. */
enum class Achievement {
    FIRST_WIN,
    DAILY_FIRST,
    NO_HINT_6,
    NO_HINT_8,
    NO_HINT_10,
    PERFECT,
    STREAK_7,
    STREAK_30,
    SOLVED_25,
}

object Achievements {
    /** Every achievement the given [stats] already satisfy. */
    fun unlocked(stats: Stats): Set<Achievement> = buildSet {
        if (stats.totalSolved >= 1) add(Achievement.FIRST_WIN)
        if (stats.solvedDays.isNotEmpty()) add(Achievement.DAILY_FIRST)
        if (stats.size(6).noHintSolved >= 1) add(Achievement.NO_HINT_6)
        if (stats.size(8).noHintSolved >= 1) add(Achievement.NO_HINT_8)
        if (stats.size(10).noHintSolved >= 1) add(Achievement.NO_HINT_10)
        if (stats.perfectSolved >= 1) add(Achievement.PERFECT)
        if (stats.bestStreak >= 7) add(Achievement.STREAK_7)
        if (stats.bestStreak >= 30) add(Achievement.STREAK_30)
        if (stats.totalSolved >= 25) add(Achievement.SOLVED_25)
    }
}
