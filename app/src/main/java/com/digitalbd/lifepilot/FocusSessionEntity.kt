
package com.digitalbd.lifepilot

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index

@Entity(
    tableName = "focus_sessions",
    indices = [
        Index(value = ["startedAt"]),
        Index(value = ["sessionType"])
    ]
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val title: String = "ফোকাস সেশন",

    val sessionType: String = "পড়াশোনা",

    val plannedDurationMinutes: Int,

    val actualDurationSeconds: Int = 0,

    val startedAt: Long = System.currentTimeMillis(),

    val completedAt: Long? = null,

    val isCompleted: Boolean = false,

    val linkedTaskId: Int? = null,

    val note: String = ""
)
