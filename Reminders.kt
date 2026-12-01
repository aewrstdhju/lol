package com.example.checklist

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object Reminders {
    private const val CHANNEL_ID = "reminders"

    private const val DEFAULT_HOUR = 20
    private const val DEFAULT_MINUTE = 0

    private fun settings(context: Context) =
        context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Время ежедневного уведомления (час, минуты). По умолчанию 20:00. */
    fun getTime(context: Context): Pair<Int, Int> {
        val p = settings(context)
        return p.getInt("hour", DEFAULT_HOUR) to p.getInt("minute", DEFAULT_MINUTE)
    }

    /** Сохраняет новое время и сразу переставляет будильник. */
    fun setTime(context: Context, hour: Int, minute: Int) {
        settings(context).edit().putInt("hour", hour).putInt("minute", minute).apply()
        scheduleNext(context)
    }

    fun ensureChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Напоминания о задачах",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = "Уведомление, если задача дня не отмечена" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Ставит будильник на ближайшие REMINDER_HOUR:00 (сегодня или завтра). */
    fun scheduleNext(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val now = LocalDateTime.now()
        val (hour, minute) = getTime(context)
        var next = now.toLocalDate().atTime(hour, minute)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val pi = PendingIntent.getBroadcast(
            context,
            1,
            Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
    }

    @SuppressLint("MissingPermission")
    fun notifyUndone(context: Context) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        val today = LocalDate.now()
        val undone = TaskRepository(context).load().filter { it.date == today && !it.done }
        if (undone.isEmpty()) return

        ensureChannel(context)
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val body = undone.joinToString("\n") { "• ${it.text}" }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Не отмечено задач: ${undone.size}")
            .setContentText(undone.first().text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(1001, notification)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        TaskRepository(context).cleanupOldMonths()
        Reminders.notifyUndone(context)
        Reminders.scheduleNext(context)
    }
}

/** После перезагрузки телефона / смены времени заново ставим будильник. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        TaskRepository(context).cleanupOldMonths()
        Reminders.scheduleNext(context)
    }
}
