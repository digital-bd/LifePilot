
package com.digitalbd.lifepilot

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class ProfileEntity(
    @PrimaryKey
    val id: Int = 1,

    val name: String = "",

    val email: String = "",

    val profession: String = "",

    val education: String = "",

    val dailyWorkHours: Int = 8,

    val dailyFocusGoalMinutes: Int = 120,

    val language: String = "বাংলা",

    val themeMode: String = "system",

    val createdAt: Long = System.currentTimeMillis(),

    val updatedAt: Long = System.currentTimeMillis()
)
