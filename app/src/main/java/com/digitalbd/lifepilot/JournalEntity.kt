
package com.digitalbd.lifepilot

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index

@Entity(
    tableName = "journal_entries",
    indices = [
        Index(value = ["entryDate"]),
        Index(value = ["category"])
    ]
)
data class JournalEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val title: String,

    val content: String,

    val category: String = "ব্যক্তিগত ডায়েরি",

    val mood: String = "",

    val tags: String = "",

    val entryDate: Long = System.currentTimeMillis(),

    val createdAt: Long = System.currentTimeMillis(),

    val updatedAt: Long = System.currentTimeMillis()
)
