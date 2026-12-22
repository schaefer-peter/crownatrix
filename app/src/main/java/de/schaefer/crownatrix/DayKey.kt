package de.schaefer.crownatrix

import java.util.Calendar

/**
 * Local calendar-day helpers. A "day key" is an `yyyyMMdd` integer, so days can be compared and
 * stored easily without java.time (minSdk 24).
 */
object DayKey {
    fun today(): Int = key(Calendar.getInstance())

    fun yesterday(): Int = key(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) })

    /** The [count] most recent day keys, newest first (index 0 is today). */
    fun recent(count: Int): List<Int> {
        val cal = Calendar.getInstance()
        return (0 until count).map {
            val day = key(cal)
            cal.add(Calendar.DAY_OF_YEAR, -1)
            day
        }
    }

    fun label(day: Int): String = "%04d-%02d-%02d".format(day / 10000, day / 100 % 100, day % 100)

    /** Weekday of [day], 0 = Monday … 6 = Sunday. */
    fun weekday(day: Int): Int = (calendar(day).get(Calendar.DAY_OF_WEEK) + 5) % 7

    /** The day key [days] before [day]. */
    fun minusDays(day: Int, days: Int): Int =
        key(calendar(day).apply { add(Calendar.DAY_OF_YEAR, -days) })

    private fun calendar(day: Int) = Calendar.getInstance().apply {
        set(day / 10000, day / 100 % 100 - 1, day % 100)
    }

    /** ISO-week key (`yyyyWW`), used to seed the weekly challenge. */
    fun week(): Int {
        val cal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
        }
        return cal.get(Calendar.YEAR) * 100 + cal.get(Calendar.WEEK_OF_YEAR)
    }

    private fun key(cal: Calendar): Int =
        cal.get(Calendar.YEAR) * 10000 + (cal.get(Calendar.MONTH) + 1) * 100 + cal.get(Calendar.DAY_OF_MONTH)
}
