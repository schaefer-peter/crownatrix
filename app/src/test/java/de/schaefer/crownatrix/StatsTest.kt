package de.schaefer.crownatrix

import org.junit.Assert.assertEquals
import org.junit.Test

class StatsTest {
    private val today = 20261222
    private val yesterday = 20261221

    @Test
    fun firstDailySolveStartsStreak() {
        val s = Stats().recordWin(8, 60, noHints = true, daily = true, today = today, yesterday = yesterday)
        assertEquals(1, s.currentStreak)
        assertEquals(1, s.bestStreak)
        assertEquals(setOf(today), s.solvedDays)
        assertEquals(1, s.totalSolved)
    }

    @Test
    fun consecutiveDayExtendsStreak() {
        val s = Stats(currentStreak = 3, bestStreak = 3, lastDailyDay = yesterday)
            .recordWin(8, 60, noHints = false, daily = true, today = today, yesterday = yesterday)
        assertEquals(4, s.currentStreak)
        assertEquals(4, s.bestStreak)
    }

    @Test
    fun solvingTwiceOnTheSameDayDoesNotExtendStreak() {
        val s = Stats(currentStreak = 2, bestStreak = 2, lastDailyDay = today)
            .recordWin(8, 60, noHints = false, daily = true, today = today, yesterday = yesterday)
        assertEquals(2, s.currentStreak)
        assertEquals(1, s.totalSolved)
    }

    @Test
    fun aGapResetsTheStreak() {
        val s = Stats(currentStreak = 5, bestStreak = 5, lastDailyDay = 20261210)
            .recordWin(8, 60, noHints = false, daily = true, today = today, yesterday = yesterday)
        assertEquals(1, s.currentStreak)
        assertEquals(5, s.bestStreak)
    }

    @Test
    fun nonDailyWinDoesNotAffectStreak() {
        val s = Stats(currentStreak = 2, bestStreak = 2, lastDailyDay = 20261210)
            .recordWin(6, 30, noHints = true, daily = false, today = today, yesterday = yesterday)
        assertEquals(2, s.currentStreak)
        assertEquals(emptySet<Int>(), s.solvedDays)
        assertEquals(1, s.size(6).solved)
        assertEquals(1, s.size(6).noHintSolved)
    }

    @Test
    fun bestTimeAndLossesAreTracked() {
        var s = Stats()
        s = s.recordWin(8, 90, noHints = false, daily = false, today = today, yesterday = yesterday)
        s = s.recordWin(8, 45, noHints = true, daily = false, today = today, yesterday = yesterday)
        s = s.recordWin(8, 120, noHints = false, daily = false, today = today, yesterday = yesterday)
        s = s.recordLoss(8)
        assertEquals(45, s.size(8).bestSeconds ?: -1)
        assertEquals(3, s.size(8).solved)
        assertEquals(1, s.size(8).noHintSolved)
        assertEquals(1, s.size(8).lost)
        assertEquals(1, s.totalLost)
    }
}
