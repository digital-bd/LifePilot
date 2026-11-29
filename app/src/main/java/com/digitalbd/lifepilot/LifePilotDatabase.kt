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
        RoutineLogEntity::class,
        ReminderEntity::class,
        DailyReviewEntity::class,
        AppSettingsEntity::class
    ],
    version = 4,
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
                        description TEXT NOT NULL,
                        dueDate INTEGER,
                        isCompleted INTEGER NOT NULL,
                        completedAt INTEGER,
                        sortOrder INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_milestones_goalId ON milestones(goalId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_milestones_isCompleted ON milestones(isCompleted)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS routines (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL,
                        frequency TEXT NOT NULL,
                        daysOfWeek TEXT NOT NULL,
                        timeOfDay TEXT NOT NULL,
                        isActive INTEGER NOT NULL,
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
                        message TEXT NOT NULL,
                        triggerAt INTEGER NOT NULL,
                        offsetMinutes INTEGER NOT NULL,
                        repeatType TEXT NOT NULL,
                        repeatInterval INTEGER NOT NULL,
                        isEnabled INTEGER NOT NULL,
                        isCompleted INTEGER NOT NULL,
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
                        highlights TEXT NOT NULL,
                        challenges TEXT NOT NULL,
                        gratitude TEXT NOT NULL,
                        tomorrowPriority TEXT NOT NULL,
                        mood TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_daily_reviews_localDate ON daily_reviews(localDate)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS app_settings (
                        id INTEGER NOT NULL PRIMARY KEY,
                        language TEXT NOT NULL,
                        themeMode TEXT NOT NULL,
                        weekStartsOn INTEGER NOT NULL,
                        defaultReminderMinutes INTEGER NOT NULL,
                        focusWorkMinutes INTEGER NOT NULL,
                        focusShortBreakMinutes INTEGER NOT NULL,
                        focusLongBreakMinutes INTEGER NOT NULL,
                        dailyFocusGoalMinutes INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                """.trimIndent())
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
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS routine_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        routineId INTEGER NOT NULL,
                        localDate TEXT NOT NULL,
                        completedAt INTEGER NOT NULL,
                        note TEXT NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_routine_logs_routineId_localDate ON routine_logs(routineId, localDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_routine_logs_localDate ON routine_logs(localDate)")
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
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
