package com.digitalbd.lifepilot

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val language: String = "বাংলা",
    val themeMode: String = "system",
    val weekStartsOn: Int = 7,
    val defaultReminderMinutes: Int = 10,
    val focusWorkMinutes: Int = 25,
    val focusShortBreakMinutes: Int = 5,
    val focusLongBreakMinutes: Int = 15,
    val dailyFocusGoalMinutes: Int = 120,
    val updatedAt: Long = System.currentTimeMillis()
)
