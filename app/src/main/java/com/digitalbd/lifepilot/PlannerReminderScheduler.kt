package com.digitalbd.lifepilot

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object PlannerReminderScheduler {
    fun schedule(context: Context, plannerId: Int, triggerAt: Long) {
        val delay = (triggerAt - System.currentTimeMillis()).coerceAtLeast(0L)
        val request = OneTimeWorkRequestBuilder<PlannerReminderWorker>()
            .setInputData(Data.Builder().putInt(PlannerReminderWorker.KEY_PLANNER_ID, plannerId).build())
            .setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork("planner-reminder-" + plannerId, ExistingWorkPolicy.REPLACE, request)
    }
    fun cancel(context: Context, plannerId: Int) {
        WorkManager.getInstance(context).cancelUniqueWork("planner-reminder-" + plannerId)
    }
}