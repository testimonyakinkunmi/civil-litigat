package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.StudyPreferences
import java.util.Calendar

object PassiveRecallScheduler {
    const val CHANNEL_ID = "legal_recall_rules_v2"
    const val EXTRA_OPEN_NOTIFICATIONS = "extra_open_notifications"
    private const val ALARM_REQUEST_CODE = 4091

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Legal Rule Recall Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Scheduled passive active-recall legal rules and weak-spot cards"
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun scheduleOrCancelReminders(context: Context, prefs: StudyPreferences) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, PassiveRecallReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.cancel(pendingIntent)

        if (!prefs.notificationsEnabled) {
            return
        }

        val intervalMs = when (prefs.notificationsPerDay) {
            1 -> AlarmManager.INTERVAL_DAY
            2 -> AlarmManager.INTERVAL_HALF_DAY
            4 -> 6L * 60L * 60L * 1000L
            else -> 4L * 60L * 60L * 1000L
        }
        val firstTriggerAt = System.currentTimeMillis() + minOf(intervalMs, 2L * 60L * 60L * 1000L)

        try {
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                firstTriggerAt,
                intervalMs,
                pendingIntent
            )
        } catch (e: Exception) {
            Log.e("PassiveRecallScheduler", "Failed scheduling reminder alarm", e)
        }
    }

    fun isInQuietHours(prefs: StudyPreferences, calendar: Calendar = Calendar.getInstance()): Boolean {
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val start = prefs.quietStartHour
        val end = prefs.quietEndHour
        if (start == end) return false
        return if (start < end) {
            hour in start until end
        } else {
            hour >= start || hour < end
        }
    }

    fun postRecallNotification(
        context: Context,
        title: String,
        body: String
    ): Boolean {
        createNotificationChannel(context)
        if (!hasNotificationPermission(context)) {
            return false
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_NOTIFICATIONS, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            System.currentTimeMillis().toInt(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        return try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
            true
        } catch (e: SecurityException) {
            Log.w("PassiveRecallScheduler", "Notification permission missing at post time", e)
            false
        } catch (e: Exception) {
            Log.e("PassiveRecallScheduler", "Failed to post notification", e)
            false
        }
    }
}
