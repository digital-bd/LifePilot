package com.digitalbd.lifepilot

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "daily_reviews", indices = [Index(value = ["localDate"], unique = true)])
data class DailyReviewEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val localDate: String,
    val highlights: String = "",
    val challenges: String = "",
    val gratitude: String = "",
    val tomorrowPriority: String = "",
    val mood: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
