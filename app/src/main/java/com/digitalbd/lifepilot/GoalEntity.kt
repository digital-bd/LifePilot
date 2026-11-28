
package com.digitalbd.lifepilot

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index

@Entity(
    tableName = "goals",
    indices = [
        Index(value = ["status"]),
        Index(value = ["targetDate"])
    ]
)
data class GoalEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val title: String,

    val description: String = "",

    val category: String = "ব্যক্তিগত",

    val goalType: String = "দীর্ঘমেয়াদি",

    val startDate: Long = System.currentTimeMillis(),

    val targetDate: Long? = null,

    val status: String = "চলমান",

    val progress: Int = 0,

    val createdAt: Long = System.currentTimeMillis(),

    val updatedAt: Long = System.currentTimeMillis()
)
