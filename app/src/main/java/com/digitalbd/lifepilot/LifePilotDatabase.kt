package com.digitalbd.lifepilot

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TaskEntity::class,
        GoalEntity::class,
        PlannerEntity::class,
        HabitEntity::class,
        HabitLogEntity::class,
        JournalEntity::class,
        FocusSessionEntity::class,
        ProfileEntity::class,
        MilestoneEntity::class,
        RoutineEntity::class,
        ReminderEntity::class,
        DailyReviewEntity::class,
        AppSettingsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class LifePilotDatabase : RoomDatabase() {

    abstract fun lifePilotDao(): LifePilotDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS milestones (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        goalId INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        dueDate INTEGER,
                        isCompleted INTEGER NOT NULL DEFAULT 0,
                        completedAt INTEGER,
                        sortOrder INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_milestones_goalId ON milestones(goalId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_milestones_isCompleted ON milestones(isCompleted)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS routines (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        frequency TEXT NOT NULL DEFAULT 'প্রতিদিন',
                        daysOfWeek TEXT NOT NULL DEFAULT '',
                        timeOfDay TEXT NOT NULL DEFAULT '',
                        isActive INTEGER NOT NULL DEFAULT 1,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_routines_isActive ON routines(isActive)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_routines_frequency ON routines(frequency)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS reminders (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        message TEXT NOT NULL DEFAULT '',
                        triggerAt INTEGER NOT NULL,
                        offsetMinutes INTEGER NOT NULL DEFAULT 0,
                        repeatType TEXT NOT NULL DEFAULT 'একবার',
                        repeatInterval INTEGER NOT NULL DEFAULT 1,
                        isEnabled INTEGER NOT NULL DEFAULT 1,
                        isCompleted INTEGER NOT NULL DEFAULT 0,
                        snoozedUntil INTEGER,
                        linkedTaskId INTEGER,
                        linkedPlannerId INTEGER,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reminders_triggerAt ON reminders(triggerAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reminders_isEnabled ON reminders(isEnabled)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS daily_reviews (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        localDate TEXT NOT NULL,
                        highlights TEXT NOT NULL DEFAULT '',
                        challenges TEXT NOT NULL DEFAULT '',
                        gratitude TEXT NOT NULL DEFAULT '',
                        tomorrowPriority TEXT NOT NULL DEFAULT '',
                        mood TEXT NOT NULL DEFAULT '',
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_daily_reviews_localDate ON daily_reviews(localDate)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS app_settings (
                        id INTEGER NOT NULL PRIMARY KEY,
                        language TEXT NOT NULL DEFAULT 'বাংলা',
                        themeMode TEXT NOT NULL DEFAULT 'system',
                        weekStartsOn INTEGER NOT NULL DEFAULT 7,
                        defaultReminderMinutes INTEGER NOT NULL DEFAULT 10,
                        focusWorkMinutes INTEGER NOT NULL DEFAULT 25,
                        focusShortBreakMinutes INTEGER NOT NULL DEFAULT 5,
                        focusLongBreakMinutes INTEGER NOT NULL DEFAULT 15,
                        dailyFocusGoalMinutes INTEGER NOT NULL DEFAULT 120,
                        updatedAt INTEGER NOT NULL
                    )
                """.trimIndent())
            }
        }

        @Volatile
        private var INSTANCE: LifePilotDatabase? = null

        fun getDatabase(context: Context): LifePilotDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    LifePilotDatabase::class.java,
                    "lifepilot_database"
                ).addMigrations(MIGRATION_1_2).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
