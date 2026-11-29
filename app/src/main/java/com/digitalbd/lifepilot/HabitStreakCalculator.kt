package com.digitalbd.lifepilot

import java.util.Calendar

internal object HabitStreakCalculator {
    fun calculateHabitStreak(logs: List<HabitLogEntity>, frequency: String, now: Long = System.currentTimeMillis()): Int {
        val completedDays = logs.filter { it.isCompleted }.map { log ->
            Calendar.getInstance().apply { timeInMillis = log.date }.let {
                it.get(Calendar.YEAR) * 1000 + it.get(Calendar.DAY_OF_YEAR)
            }
        }.toSet()
        val today = Calendar.getInstance().apply { timeInMillis = now }
        if (frequency != "প্রতিদিন") {
            val week = (today.clone() as Calendar).apply {
                firstDayOfWeek = Calendar.SATURDAY
                set(Calendar.DAY_OF_WEEK, Calendar.SATURDAY)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            var streak = 0
            repeat(520) {
                val weekStart = week.timeInMillis
                val weekEnd = (week.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 7) }.timeInMillis
                val hasCompletion = logs.any { it.isCompleted && it.date >= weekStart && it.date < weekEnd }
                if (hasCompletion) streak++ else return streak
                week.add(Calendar.DAY_OF_YEAR, -7)
            }
            return streak
        }
        val yesterday = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val todayKey = today.get(Calendar.YEAR) * 1000 + today.get(Calendar.DAY_OF_YEAR)
        val yesterdayKey = yesterday.get(Calendar.YEAR) * 1000 + yesterday.get(Calendar.DAY_OF_YEAR)
        var cursor = if (todayKey in completedDays) today else if (yesterdayKey in completedDays) yesterday else return 0
        var streak = 0
        while (true) {
            val key = cursor.get(Calendar.YEAR) * 1000 + cursor.get(Calendar.DAY_OF_YEAR)
            if (key !in completedDays) break
            streak++
            cursor.add(Calendar.DAY_OF_YEAR, -1)
        }
        return streak
    }
}
