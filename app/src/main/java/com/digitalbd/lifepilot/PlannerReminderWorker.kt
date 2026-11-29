package com.digitalbd.lifepilot

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.first
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class PlannerReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val plannerId = inputData.getInt(KEY_PLANNER_ID, -1)
        if (plannerId <= 0) return Result.failure()
        val app = applicationContext as LifePilotApplication
        val item = app.repository.getPlannerItem(plannerId) ?: return Result.success()
        if (item.isCompleted) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            // Keep the scheduled reminder pending; WorkManager retries after the user grants permission.
            return Result.retry()
        }
        val english = app.repository.appSettings.first()?.language == "English"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, if (english) "Planner reminders" else "পরিকল্পনার রিমাইন্ডার", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val message = item.description.ifBlank { if (english) "Your scheduled time has arrived." else "আপনার নির্ধারিত সময় হয়েছে।" }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("LifePilot • " + item.title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT).setAutoCancel(true).build()
        NotificationManagerCompat.from(applicationContext).notify(plannerId, notification)
        return Result.success()
    }
    companion object { const val KEY_PLANNER_ID = "planner_id"; const val CHANNEL_ID = "lifepilot_planner_reminders" }
}