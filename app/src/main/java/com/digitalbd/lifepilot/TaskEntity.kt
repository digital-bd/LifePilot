
package com.digitalbd.lifepilot

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index

@Entity(
    tableName = "tasks",
    indices = [
        Index(value = ["isCompleted"]),
        Index(value = ["dueDate"])
    ]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val title: String,

    val description: String = "",

    val category: String = "ব্যক্তিগত",

    val priority: String = "সাধারণ",

    val dueDate: Long? = null,

    val scheduledAt: Long? = null,

    val isCompleted: Boolean = false,

    val createdAt: Long = System.currentTimeMillis(),

    val completedAt: Long? = null,

    val goalId: Int? = null,

    val repeatType: String = "কোনো পুনরাবৃত্তি নেই"
)
