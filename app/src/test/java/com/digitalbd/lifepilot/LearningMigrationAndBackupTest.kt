package com.digitalbd.lifepilot

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.digitalbd.lifepilot.learning.LessonProgressEntity
import com.digitalbd.lifepilot.learning.QuestionAttemptEntity
import com.digitalbd.lifepilot.learning.StudyBookmarkEntity
import com.digitalbd.lifepilot.learning.StudyNoteEntity
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.json.JSONObject

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LearningMigrationAndBackupTest {
    private lateinit var database: LifePilotDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            LifePilotDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun migration45CreatesLearningTablesAndPreservesExistingRows() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callback = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE legacy_tasks (id INTEGER PRIMARY KEY NOT NULL, title TEXT NOT NULL)")
                db.execSQL("INSERT INTO legacy_tasks(id, title) VALUES (7, 'আগের কাজ')")
            }
            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(callback)
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        try {
            val db = helper.writableDatabase
            LifePilotDatabase.MIGRATION_4_5.migrate(db)

            val expectedTables = listOf(
                "lesson_progress", "study_bookmarks", "study_notes", "question_attempts"
            )
            expectedTables.forEach { table ->
                db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$table'").use {
                    assertTrue("Missing migrated table: $table", it.moveToFirst())
                }
            }
            db.query("SELECT title FROM legacy_tasks WHERE id = 7").use {
                assertTrue(it.moveToFirst())
                assertEquals("আগের কাজ", it.getString(0))
            }
            val expectedIndexes = listOf(
                "index_lesson_progress_courseId", "index_lesson_progress_updatedAt",
                "index_study_bookmarks_contentType", "index_study_bookmarks_createdAt",
                "index_study_notes_contentId", "index_study_notes_updatedAt",
                "index_question_attempts_questionId", "index_question_attempts_attemptedAt"
            )
            expectedIndexes.forEach { index ->
                db.query("SELECT name FROM sqlite_master WHERE type='index' AND name='$index'").use {
                    assertTrue("Missing migrated index: $index", it.moveToFirst())
                }
            }
        } finally {
            helper.close()
        }
    }

    @Test
    fun roomVersionFourDatabaseUpgradesToFiveWithoutLosingLifeManagementData() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "lifepilot-migration-v4-test.db"
        context.deleteDatabase(name)

        val oldDatabase = Room.databaseBuilder(
            context, LifePilotDatabase::class.java, name
        ).build()
        oldDatabase.lifePilotDao().insertTask(TaskEntity(title = "আগের সংরক্ষিত কাজ"))
        oldDatabase.lifePilotDao().insertGoal(GoalEntity(title = "আগের লক্ষ্য"))
        oldDatabase.close()

        val path = context.getDatabasePath(name).absolutePath
        val raw = SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READWRITE)
        try {
            listOf("lesson_progress", "study_bookmarks", "study_notes", "question_attempts")
                .forEach { raw.execSQL("DROP TABLE IF EXISTS `$it`") }
            raw.execSQL("PRAGMA user_version = 4")
        } finally {
            raw.close()
        }

        val upgraded = Room.databaseBuilder(
            context, LifePilotDatabase::class.java, name
        ).addMigrations(LifePilotDatabase.MIGRATION_4_5).build()
        try {
            val dao = upgraded.lifePilotDao()
            assertEquals("আগের সংরক্ষিত কাজ", dao.observeTasks().first().single().title)
            assertEquals("আগের লক্ষ্য", dao.observeGoals().let { kotlinx.coroutines.flow.first(it) }.single().title)
            assertTrue(dao.observeLessonProgress().let { kotlinx.coroutines.flow.first(it) }.isEmpty())
            assertTrue(dao.observeStudyBookmarks().let { kotlinx.coroutines.flow.first(it) }.isEmpty())
            assertTrue(dao.observeStudyNotes().let { kotlinx.coroutines.flow.first(it) }.isEmpty())
            assertTrue(dao.observeQuestionAttempts().let { kotlinx.coroutines.flow.first(it) }.isEmpty())
        } finally {
            upgraded.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun backupRestoreRoundTripPreservesLegacyAndAllLearningRecords() = runBlocking {
        val dao = database.lifePilotDao()
        dao.insertTask(TaskEntity(title = "পুরোনো কাজ"))
        dao.saveLessonProgress(LessonProgressEntity("lesson-1", "course-1", true, 240))
        dao.saveStudyBookmark(StudyBookmarkEntity("lesson-1", "lesson", "বাংলা পাঠ"))
        dao.saveStudyNote(StudyNoteEntity(contentId = "lesson-1", title = "নোট", body = "গুরুত্বপূর্ণ"))
        dao.saveQuestionAttempt(QuestionAttemptEntity(questionId = "question-1", selectedOptionIndex = 2, isCorrect = true))

        val backup = LifePilotBackup.exportJson(database)
        val root = JSONObject(backup)
        assertEquals(3, root.getInt("version"))
        val learningTables = root.getJSONObject("tables")
        listOf("lesson_progress", "study_bookmarks", "study_notes", "question_attempts").forEach {
            assertEquals(1, learningTables.getJSONArray(it).length())
        }

        database.openHelper.writableDatabase.apply {
            listOf("question_attempts", "study_notes", "study_bookmarks", "lesson_progress", "tasks")
                .forEach { execSQL("DELETE FROM `$it`") }
        }
        val restored = LifePilotBackup.restoreJson(database, backup)
        assertEquals(5, restored)
        assertEquals("পুরোনো কাজ", dao.observeTasks().let { kotlinx.coroutines.flow.first(it) }.single().title)
        assertEquals(240, dao.getLessonProgress("lesson-1")?.lastPosition)
        assertEquals("বাংলা পাঠ", dao.observeStudyBookmarks().let { kotlinx.coroutines.flow.first(it) }.single().title)
        assertEquals("গুরুত্বপূর্ণ", dao.observeStudyNotes().let { kotlinx.coroutines.flow.first(it) }.single().body)
        assertEquals(true, dao.observeAttemptsForQuestion("question-1").let { kotlinx.coroutines.flow.first(it) }.single().isCorrect)
    }

    @Test
    fun versionTwoBackupRemainsRestorableWithoutLearningTables() = runBlocking {
        val dao = database.lifePilotDao()
        dao.insertTask(TaskEntity(title = "পুরোনো ব্যাকআপের কাজ"))
        val root = JSONObject(LifePilotBackup.exportJson(database))
        root.put("version", 2)
        val tables = root.getJSONObject("tables")
        listOf("lesson_progress", "study_bookmarks", "study_notes", "question_attempts")
            .forEach { tables.remove(it) }

        val restored = LifePilotBackup.restoreJson(database, root.toString())
        assertEquals(1, restored)
        assertEquals("পুরোনো ব্যাকআপের কাজ", dao.observeTasks().first().single().title)
        listOf("lesson_progress", "study_bookmarks", "study_notes", "question_attempts").forEach { table ->
            database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM `$table`").use {
                assertTrue(it.moveToFirst())
                assertEquals(0, it.getInt(0))
            }
        }
    }
}
