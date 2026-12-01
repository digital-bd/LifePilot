package com.digitalbd.lifepilot

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.digitalbd.lifepilot.learning.LessonProgressEntity
import com.digitalbd.lifepilot.learning.QuestionAttemptEntity
import com.digitalbd.lifepilot.learning.StudyBookmarkEntity
import com.digitalbd.lifepilot.learning.StudyNoteEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LearningPersistenceTest {
    private lateinit var database: LifePilotDatabase
    private lateinit var dao: LifePilotDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            LifePilotDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = database.lifePilotDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun lessonProgressSurvivesReadAndUpdate() = runBlocking {
        dao.saveLessonProgress(LessonProgressEntity(
            lessonId = "lesson-1",
            courseId = "course-1",
            completed = false,
            lastPosition = 120
        ))

        val saved = dao.getLessonProgress("lesson-1")
        assertEquals(120, saved?.lastPosition)
        assertEquals(false, saved?.completed)

        dao.saveLessonProgress(saved!!.copy(completed = true, lastPosition = 500))
        val updated = dao.getLessonProgress("lesson-1")
        assertEquals(500, updated?.lastPosition)
        assertEquals(true, updated?.completed)
        assertEquals(1, dao.observeLessonProgress().first().size)
    }

    @Test
    fun bookmarksCanBeSavedObservedAndDeleted() = runBlocking {
        dao.saveStudyBookmark(StudyBookmarkEntity(
            contentId = "lesson-1",
            contentType = "lesson",
            title = "বাংলা ব্যাকরণ"
        ))

        assertEquals("বাংলা ব্যাকরণ", dao.observeStudyBookmarks().first().single().title)
        dao.deleteStudyBookmark("lesson-1")
        assertTrue(dao.observeStudyBookmarks().first().isEmpty())
    }

    @Test
    fun notesCanBeCreatedUpdatedAndDeleted() = runBlocking {
        val id = dao.saveStudyNote(StudyNoteEntity(
            contentId = "personal:test",
            title = "প্রথম নোট",
            body = "পরীক্ষার প্রস্তুতি"
        ))

        val saved = dao.observeStudyNotes().first().single()
        assertEquals(id, saved.id)
        assertEquals("প্রথম নোট", saved.title)

        dao.updateStudyNote(saved.copy(title = "সংশোধিত নোট", body = "নতুন লেখা"))
        val updated = dao.observeStudyNotes().first().single()
        assertEquals("সংশোধিত নোট", updated.title)
        assertEquals("নতুন লেখা", updated.body)

        dao.deleteStudyNote(updated)
        assertTrue(dao.observeStudyNotes().first().isEmpty())
    }

    @Test
    fun questionAttemptsKeepSkippedAndAnsweredRecords() = runBlocking {
        dao.saveQuestionAttempt(QuestionAttemptEntity(
            questionId = "question-1",
            selectedOptionIndex = 2,
            isCorrect = true
        ))
        dao.saveQuestionAttempt(QuestionAttemptEntity(
            questionId = "question-2",
            selectedOptionIndex = null,
            isCorrect = null
        ))

        val attempts = dao.observeQuestionAttempts().first()
        assertEquals(2, attempts.size)
        assertEquals(2, dao.observeAttemptsForQuestion("question-1").first().single().selectedOptionIndex)
        assertNull(dao.observeAttemptsForQuestion("question-2").first().single().selectedOptionIndex)
    }

    @Test
    fun learningRecordsAreIncludedInPersonalRecordCount() = runBlocking {
        dao.saveLessonProgress(LessonProgressEntity("lesson-1", "course-1"))
        dao.saveStudyBookmark(StudyBookmarkEntity("lesson-1", "lesson", "Lesson"))
        dao.saveStudyNote(StudyNoteEntity(contentId = "lesson-1", title = "Note", body = "Body"))
        dao.saveQuestionAttempt(QuestionAttemptEntity(questionId = "question-1", selectedOptionIndex = 0, isCorrect = true))

        assertEquals(4, dao.countPersonalRecords())
    }
}
