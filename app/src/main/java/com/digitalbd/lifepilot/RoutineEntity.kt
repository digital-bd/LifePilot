package com.digitalbd.lifepilot

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "routines", indices = [Index(value = ["isActive"]), Index(value = ["frequency"])])
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val description: String = "",
    val frequency: String = "প্রতিদিন",
    val daysOfWeek: String = "",
    val timeOfDay: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
