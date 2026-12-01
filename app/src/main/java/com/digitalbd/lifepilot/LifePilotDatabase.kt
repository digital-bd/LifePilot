package com.digitalbd.lifepilot

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.digitalbd.lifepilot.learning.LessonProgressEntity
import com.digitalbd.lifepilot.learning.StudyBookmarkEntity
import com.digitalbd.lifepilot.learning.StudyNoteEntity
import com.digitalbd.lifepilot.learning.QuestionAttemptEntity

@Database(
    entities = [
        TaskEntity::class, GoalEntity::class, PlannerEntity::class, HabitEntity::class,
        HabitLogEntity::class, JournalEntity::class, FocusSessionEntity::class,
        ProfileEntity::class, MilestoneEntity::class, RoutineEntity::class,
        RoutineLogEntity::class, ReminderEntity::class, DailyReviewEntity::class,
        AppSettingsEntity::class, LessonProgressEntity::class, StudyBookmarkEntity::class,
        StudyNoteEntity::class, QuestionAttemptEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class LifePilotDatabase : RoomDatabase() {
    abstract fun lifePilotDao(): LifePilotDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE IF NOT EXISTS milestones (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, goalId INTEGER NOT NULL, title TEXT NOT NULL, description TEXT NOT NULL, dueDate INTEGER, isCompleted INTEGER NOT NULL, completedAt INTEGER, sortOrder INTEGER NOT NULL, createdAt INTEGER NOT NULL)""")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_milestones_goalId ON milestones(goalId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_milestones_isCompleted ON milestones(isCompleted)")
                db.execSQL("""CREATE TABLE IF NOT EXISTS routines (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, description TEXT NOT NULL, frequency TEXT NOT NULL, daysOfWeek TEXT NOT NULL, timeOfDay TEXT NOT NULL, isActive INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)""")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_routines_isActive ON routines(isActive)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_routines_frequency ON routines(frequency)")
                db.execSQL("""CREATE TABLE IF NOT EXISTS reminders (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, message TEXT NOT NULL, triggerAt INTEGER NOT NULL, offsetMinutes INTEGER NOT NULL, repeatType TEXT NOT NULL, repeatInterval INTEGER NOT NULL, isEnabled INTEGER NOT NULL, isCompleted INTEGER NOT NULL, snoozedUntil INTEGER, linkedTaskId INTEGER, linkedPlannerId INTEGER, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)""")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reminders_triggerAt ON reminders(triggerAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reminders_isEnabled ON reminders(isEnabled)")
                db.execSQL("""CREATE TABLE IF NOT EXISTS daily_reviews (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, localDate TEXT NOT NULL, highlights TEXT NOT NULL, challenges TEXT NOT NULL, gratitude TEXT NOT NULL, tomorrowPriority TEXT NOT NULL, mood TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)""")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_daily_reviews_localDate ON daily_reviews(localDate)")
                db.execSQL("""CREATE TABLE IF NOT EXISTS app_settings (id INTEGER NOT NULL PRIMARY KEY, language TEXT NOT NULL, themeMode TEXT NOT NULL, weekStartsOn INTEGER NOT NULL, defaultReminderMinutes INTEGER NOT NULL, focusWorkMinutes INTEGER NOT NULL, focusShortBreakMinutes INTEGER NOT NULL, focusLongBreakMinutes INTEGER NOT NULL, dailyFocusGoalMinutes INTEGER NOT NULL, updatedAt INTEGER NOT NULL)""")
            }
        }
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN focusTimerRunning INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN focusTimerEndAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN focusTimerRemainingMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN focusTimerStartedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN focusTimerElapsedBeforeMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN focusTimerPlannedMinutes INTEGER NOT NULL DEFAULT 25")
            }
        }
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE IF NOT EXISTS routine_logs (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, routineId INTEGER NOT NULL, localDate TEXT NOT NULL, completedAt INTEGER NOT NULL, note TEXT NOT NULL)""")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_routine_logs_routineId_localDate ON routine_logs(routineId, localDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_routine_logs_localDate ON routine_logs(localDate)")
            }
        }
        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE IF NOT EXISTS lesson_progress (lessonId TEXT NOT NULL PRIMARY KEY, courseId TEXT NOT NULL, completed INTEGER NOT NULL, lastPosition INTEGER NOT NULL, updatedAt INTEGER NOT NULL)""")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_lesson_progress_courseId ON lesson_progress(courseId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_lesson_progress_updatedAt ON lesson_progress(updatedAt)")
                db.execSQL("""CREATE TABLE IF NOT EXISTS study_bookmarks (contentId TEXT NOT NULL PRIMARY KEY, contentType TEXT NOT NULL, title TEXT NOT NULL, createdAt INTEGER NOT NULL)""")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_study_bookmarks_contentType ON study_bookmarks(contentType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_study_bookmarks_createdAt ON study_bookmarks(createdAt)")
                db.execSQL("""CREATE TABLE IF NOT EXISTS study_notes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, contentId TEXT NOT NULL, title TEXT NOT NULL, body TEXT NOT NULL, updatedAt INTEGER NOT NULL)""")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_study_notes_contentId ON study_notes(contentId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_study_notes_updatedAt ON study_notes(updatedAt)")
                db.execSQL("""CREATE TABLE IF NOT EXISTS question_attempts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, questionId TEXT NOT NULL, selectedOptionIndex INTEGER, isCorrect INTEGER, attemptedAt INTEGER NOT NULL)""")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_question_attempts_questionId ON question_attempts(questionId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_question_attempts_attemptedAt ON question_attempts(attemptedAt)")
            }
        }

        @Volatile private var INSTANCE: LifePilotDatabase? = null
        fun getDatabase(context: Context): LifePilotDatabase =
            INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(context.applicationContext, LifePilotDatabase::class.java, "lifepilot_database")
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build().also { INSTANCE = it }
            }
    }
}
