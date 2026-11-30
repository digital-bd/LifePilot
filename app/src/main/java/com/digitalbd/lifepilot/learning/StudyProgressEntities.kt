package com.digitalbd.lifepilot.learning

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** User-owned study data. Canonical course/question content stays remote. */
@Entity(tableName = "lesson_progress", indices = [Index("courseId"), Index("updatedAt")])
data class LessonProgressEntity(
    @PrimaryKey val lessonId: String,
    val courseId: String,
    val completed: Boolean = false,
    val lastPosition: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "study_bookmarks", indices = [Index("contentType"), Index("createdAt")])
data class StudyBookmarkEntity(
    @PrimaryKey val contentId: String,
    val contentType: String,
    val title: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "study_notes", indices = [Index("contentId"), Index("updatedAt")])
data class StudyNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contentId: String,
    val title: String,
    val body: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "question_attempts", indices = [Index("questionId"), Index("attemptedAt")])
data class QuestionAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val questionId: String,
    val selectedOptionIndex: Int?,
    val isCorrect: Boolean?,
    val attemptedAt: Long = System.currentTimeMillis()
)
