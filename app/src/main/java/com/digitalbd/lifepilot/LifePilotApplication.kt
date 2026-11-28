
package com.digitalbd.lifepilot

import android.app.Application

class LifePilotApplication : Application() {

    val database by lazy {
        LifePilotDatabase.getDatabase(this)
    }

    val repository by lazy {
        LifePilotRepository(database.lifePilotDao())
    }
}
