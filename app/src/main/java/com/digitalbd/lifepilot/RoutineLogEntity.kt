package com.digitalbd.lifepilot

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "routine_logs",
    indices = [Index(value = ["routineId", "localDate"], unique = true), Index(value = ["localDate"])]
)
data class RoutineLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val routineId: Int,
    val localDate: String,
    val completedAt: Long = System.currentTimeMillis(),
    val note: String = ""
)
