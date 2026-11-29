package com.digitalbd.lifepilot

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "reminders", indices = [Index(value = ["triggerAt"]), Index(value = ["isEnabled"])])
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val message: String = "",
    val triggerAt: Long,
    val offsetMinutes: Int = 0,
    val repeatType: String = "একবার",
    val repeatInterval: Int = 1,
    val isEnabled: Boolean = true,
    val isCompleted: Boolean = false,
    val snoozedUntil: Long? = null,
    val linkedTaskId: Int? = null,
    val linkedPlannerId: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
