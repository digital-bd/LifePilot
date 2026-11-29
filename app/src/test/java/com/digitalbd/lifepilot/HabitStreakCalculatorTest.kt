package com.digitalbd.lifepilot

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class HabitStreakCalculatorTest {
    private fun dayOffset(now: Long, offset: Int): Long =
        Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, offset)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun log(date: Long) = HabitLogEntity(
        habitId = 1,
        date = date,
        completedCount = 1,
        isCompleted = true
    )

    @Test
    fun dailyStreakCountsConsecutiveDaysIncludingToday() {
        val now = System.currentTimeMillis()
        val logs = listOf(log(dayOffset(now, 0)), log(dayOffset(now, -1)), log(dayOffset(now, -2)))
        assertEquals(3, HabitStreakCalculator.calculateHabitStreak(logs, "প্রতিদিন", now))
    }

    @Test
    fun dailyStreakCanContinueWhenTodayIsNotYetCompleted() {
        val now = System.currentTimeMillis()
        val logs = listOf(log(dayOffset(now, -1)), log(dayOffset(now, -2)))
        assertEquals(2, HabitStreakCalculator.calculateHabitStreak(logs, "প্রতিদিন", now))
    }

    @Test
    fun dailyStreakStopsAtFirstMissedDay() {
        val now = System.currentTimeMillis()
        val logs = listOf(log(dayOffset(now, 0)), log(dayOffset(now, -2)))
        assertEquals(1, HabitStreakCalculator.calculateHabitStreak(logs, "প্রতিদিন", now))
    }
}
