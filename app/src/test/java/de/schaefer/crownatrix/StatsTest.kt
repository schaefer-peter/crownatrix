package de.schaefer.crownatrix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsTest {
    private val today = 20261222
    private val yesterday = 20261221

    private fun win(size: Int, noHints: Boolean = true, perfect: Boolean = true, daily: Boolean = false) =
        Stats().recordWin(size, 60, noHints, perfect, daily, today, yesterday)

    @Test
    fun firstDailySolveStartsStreak() {
        val s = Stats().recordWin(8, 60, noHints = true, perfect = true, daily = true, today = today, yesterday = yesterday)
        assertEquals(1, s.currentStreak)
        assertEquals(1, s.bestStreak)
        assertEquals(setOf(today), s.solvedDays)
        assertEquals(1, s.totalSolved)
    }

    @Test
    fun consecutiveDayExtendsStreak() {
        val s = Stats(currentStreak = 3, bestStreak = 3, lastDailyDay = yesterday)
            .recordWin(8, 60, noHints = false, perfect = false, daily = true, today = today, yesterday = yesterday)
        assertEquals(4, s.currentStreak)
        assertEquals(4, s.bestStreak)
    }

    @Test
    fun solvingTwiceOnTheSameDayDoesNotExtendStreak() {
        val s = Stats(currentStreak = 2, bestStreak = 2, lastDailyDay = today)
            .recordWin(8, 60, noHints = false, perfect = false, daily = true, today = today, yesterday = yesterday)
        assertEquals(2, s.currentStreak)
        assertEquals(1, s.totalSolved)
    }

    @Test
    fun aGapResetsTheStreak() {
        val s = Stats(currentStreak = 5, bestStreak = 5, lastDailyDay = 20261210)
            .recordWin(8, 60, noHints = false, perfect = false, daily = true, today = today, yesterday = yesterday)
        assertEquals(1, s.currentStreak)
        assertEquals(5, s.bestStreak)
    }

    @Test
    fun nonDailyWinDoesNotAffectStreak() {
        val s = Stats(currentStreak = 2, bestStreak = 2, lastDailyDay = 20261210)
            .recordWin(6, 30, noHints = true, perfect = true, daily = false, today = today, yesterday = yesterday)
        assertEquals(2, s.currentStreak)
        assertEquals(emptySet<Int>(), s.solvedDays)
        assertEquals(1, s.size(6).solved)
        assertEquals(1, s.size(6).noHintSolved)
    }

    @Test
    fun bestTimeAndLossesAreTracked() {
        var s = Stats()
        s = s.recordWin(8, 90, noHints = false, perfect = false, daily = false, today = today, yesterday = yesterday)
        s = s.recordWin(8, 45, noHints = true, perfect = true, daily = false, today = today, yesterday = yesterday)
        s = s.recordWin(8, 120, noHints = false, perfect = false, daily = false, today = today, yesterday = yesterday)
        s = s.recordLoss(8)
        assertEquals(45, s.size(8).bestSeconds ?: -1)
        assertEquals(3, s.size(8).solved)
        assertEquals(1, s.size(8).noHintSolved)
        assertEquals(1, s.size(8).lost)
        assertEquals(1, s.totalLost)
    }

    @Test
    fun starsReflectHelpAndHearts() {
        assertEquals(3, earnedStars(noHints = true, perfect = true))
        assertEquals(2, earnedStars(noHints = true, perfect = false))
        assertEquals(2, earnedStars(noHints = false, perfect = true))
        assertEquals(1, earnedStars(noHints = false, perfect = false))
    }

    @Test
    fun starsAccumulateAndPerfectWinsAreCounted() {
        var s = win(8, noHints = true, perfect = true)
        s = s.recordWin(8, 60, noHints = false, perfect = true, daily = false, today = today, yesterday = yesterday)
        assertEquals(5, s.totalStars)
        assertEquals(2, s.perfectSolved)
    }

    @Test
    fun achievementsUnlockFromStats() {
        assertTrue(Achievements.unlocked(Stats()).isEmpty())

        val daily = win(8, noHints = true, perfect = true, daily = true)
        assertTrue(Achievement.FIRST_WIN in Achievements.unlocked(daily))
        assertTrue(Achievement.DAILY_FIRST in Achievements.unlocked(daily))
        assertTrue(Achievement.NO_HINT_8 in Achievements.unlocked(daily))
        assertTrue(Achievement.PERFECT in Achievements.unlocked(daily))

        assertTrue(Achievement.NO_HINT_6 in Achievements.unlocked(win(6, noHints = true, perfect = false)))

        val streak = Stats(bestStreak = 7)
        assertTrue(Achievement.STREAK_7 in Achievements.unlocked(streak))
        assertTrue(Achievement.STREAK_30 !in Achievements.unlocked(streak))
    }

    @Test
    fun cleanWinsEarnMoreTokens() {
        assertEquals(2, win(8, noHints = true).tokens)
        assertEquals(1, win(8, noHints = false).tokens)
    }

    @Test
    fun spendingTokensNeverGoesNegative() {
        assertEquals(0, Stats(tokens = 0).spendToken().tokens)
        assertEquals(1, Stats(tokens = 2).spendToken().tokens)
    }

    @Test
    fun tokensAreCapped() {
        val s = Stats(tokens = Stats.MAX_TOKENS)
            .recordWin(8, 60, noHints = true, perfect = true, daily = false, today = today, yesterday = yesterday)
        assertEquals(Stats.MAX_TOKENS, s.tokens)
    }

    @Test
    fun xpAndLevelFollowTheStars() {
        val s = win(8, noHints = true, perfect = true) // 3 stars
        assertEquals(3 * Stats.XP_PER_STAR, s.xp)
        assertEquals(1, s.level)

        val leveled = Stats(xp = Stats.XP_PER_LEVEL)
        assertEquals(2, leveled.level)
        assertEquals(0f, leveled.levelProgress)
    }

    @Test
    fun boardStylesUnlockWithLevel() {
        assertEquals(1, BoardStyle.CLASSIC.unlockLevel)
        assertEquals(1, BoardStyle.MONO.unlockLevel)
        assertTrue(Stats().isUnlocked(BoardStyle.CLASSIC))
        assertTrue(Stats().isUnlocked(BoardStyle.MONO))
        assertTrue(!Stats().isUnlocked(BoardStyle.PASTEL))

        val leveled = Stats(xp = (BoardStyle.VIVID.unlockLevel - 1) * Stats.XP_PER_LEVEL)
        assertTrue(leveled.isUnlocked(BoardStyle.PASTEL))
        assertTrue(leveled.isUnlocked(BoardStyle.VIVID))
    }
}
