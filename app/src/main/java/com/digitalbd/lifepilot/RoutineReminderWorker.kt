package com.digitalbd.lifepilot

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import androidx.work.workDataOf
import java.util.Calendar
import java.util.concurrent.TimeUnit

object RoutineReminderScheduler {
    private fun nextTrigger(routine: RoutineEntity, now: Long = System.currentTimeMillis()): Long? {
        val parts = routine.timeOfDay.split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
        val minute = parts[1].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
        val allowedDays = if (routine.frequency == "সাপ্তাহিক") {
            routine.daysOfWeek.split(",").mapNotNull { it.toIntOrNull() }.filter { it in 1..7 }.toSet()
        } else emptySet()
        if (routine.frequency == "সাপ্তাহিক" && allowedDays.isEmpty()) return null
        val candidate = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        repeat(8) {
            if (candidate.timeInMillis > now &&
                (routine.frequency != "সাপ্তাহিক" || candidate.get(Calendar.DAY_OF_WEEK) in allowedDays)
            ) return candidate.timeInMillis
            candidate.add(Calendar.DAY_OF_YEAR, 1)
        }
        return null
    }

    fun schedule(context: Context, routine: RoutineEntity) {
        cancel(context, routine.id)
        if (!routine.isActive) return
        val at = nextTrigger(routine) ?: return
        val request = OneTimeWorkRequestBuilder<RoutineReminderWorker>()
            .setInputData(workDataOf("routineId" to routine.id))
            .setInitialDelay((at - System.currentTimeMillis()).coerceAtLeast(0L), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("life-routine-${routine.id}", ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context, id: Int) {
        WorkManager.getInstance(context).cancelUniqueWork("life-routine-$id")
    }
}

class RoutineReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getInt("routineId", -1)
        if (id < 1) return Result.failure()
        val app = applicationContext as LifePilotApplication
        val routine = app.repository.getRoutine(id) ?: return Result.success()
        if (!routine.isActive) return Result.success()
        val allowed = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (allowed) {
            val english = app.repository.appSettings.first()?.language == "English"
            val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= 26) {
                manager.createNotificationChannel(NotificationChannel("life_routines", if (english) "LifePilot routines" else "LifePilot রুটিন", NotificationManager.IMPORTANCE_DEFAULT))
            }
            val notification = NotificationCompat.Builder(applicationContext, "life_routines")
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(routine.title)
                .setContentText(if (english) "It’s time for your scheduled routine" else "আপনার নির্ধারিত রুটিনের সময় হয়েছে")
                .setAutoCancel(true)
                .build()
            manager.notify(200000 + id, notification)
        }
        RoutineReminderScheduler.schedule(applicationContext, routine)
        return Result.success()
    }
}
