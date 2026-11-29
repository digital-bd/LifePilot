package com.digitalbd.lifepilot

import android.app.Application
import androidx.work.Configuration

class LifePilotApplication : Application(), Configuration.Provider {
    val database by lazy { LifePilotDatabase.getDatabase(this) }
    val repository by lazy { LifePilotRepository(database.lifePilotDao(), applicationContext) }
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()
}