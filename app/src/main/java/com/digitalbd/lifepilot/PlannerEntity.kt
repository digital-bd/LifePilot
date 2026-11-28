
package com.digitalbd.lifepilot

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index

@Entity(
    tableName = "planner_items",
    indices = [
        Index(value = ["startAt"]),
        Index(value = ["itemType"])
    ]
)
data class PlannerEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val title: String,

    val description: String = "",

    val itemType: String = "ব্যক্তিগত কাজ",

    val startAt: Long,

    val endAt: Long? = null,

    val isAllDay: Boolean = false,

    val reminderMinutes: Int? = null,

    val isCompleted: Boolean = false,

    val linkedTaskId: Int? = null,

    val linkedGoalId: Int? = null,

    val createdAt: Long = System.currentTimeMillis()
)
