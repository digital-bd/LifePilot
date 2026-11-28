
package com.digitalbd.lifepilot

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index

@Entity(
    tableName = "habits",
    indices = [
        Index(value = ["isActive"]),
        Index(value = ["category"])
    ]
)
data class HabitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val title: String,

    val description: String = "",

    val category: String = "ব্যক্তিগত",

    val frequency: String = "প্রতিদিন",

    val targetCount: Int = 1,

    val isActive: Boolean = true,

    val startDate: Long = System.currentTimeMillis(),

    val createdAt: Long = System.currentTimeMillis()
)
