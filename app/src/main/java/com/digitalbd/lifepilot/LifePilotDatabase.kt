
package com.digitalbd.lifepilot

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TaskEntity::class,
        GoalEntity::class,
        PlannerEntity::class,
        HabitEntity::class,
        HabitLogEntity::class,
        JournalEntity::class,
        FocusSessionEntity::class,
        ProfileEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LifePilotDatabase : RoomDatabase() {

    abstract fun lifePilotDao(): LifePilotDao

    companion object {

        @Volatile
        private var INSTANCE: LifePilotDatabase? = null

        fun getDatabase(context: Context): LifePilotDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    LifePilotDatabase::class.java,
                    "lifepilot_database"
                ).build()

                INSTANCE = instance
                instance
            }
        }
    }
}
