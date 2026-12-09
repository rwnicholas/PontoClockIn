package com.ponto.clockin.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.ponto.clockin.MainActivity
import com.ponto.clockin.domain.NextClockInPlan
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class NextClockInScheduler(context: Context) {

    private val appContext: Context = context.applicationContext

    private val alarmManager: AlarmManager =
        appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canScheduleExactAlarms(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

    fun schedule(plan: NextClockInPlan) {
        val formattedTime = Instant.ofEpochMilli(plan.targetTimeMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
            .format(TIME_FORMATTER)

        val title = "Próximo Clock-in: ${plan.expectedType.label} ($formattedTime)"
        val intent = Intent(appContext, ClockInReminderReceiver::class.java).apply {
            action = ACTION_CLOCKIN_REMINDER
            putExtra(ClockInReminderReceiver.EXTRA_TITLE, title)
            putExtra(ClockInReminderReceiver.EXTRA_MESSAGE, plan.description)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canScheduleExact = canScheduleExactAlarms()

        if (canScheduleExact) {
            val showIntent = PendingIntent.getActivity(
                appContext,
                SHOW_REQUEST_CODE,
                Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            // setAlarmClock bypasses Doze mode and OEM background throttling even when the app is closed
            alarmManager.setAlarmClock(
                AlarmManager.AlarmClockInfo(plan.triggerTimeMillis, showIntent),
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                plan.triggerTimeMillis,
                pendingIntent
            )
        }
    }

    fun cancel() {
        val intent = Intent(appContext, ClockInReminderReceiver::class.java).apply {
            action = ACTION_CLOCKIN_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    companion object {
        const val ACTION_CLOCKIN_REMINDER = "com.ponto.clockin.ACTION_CLOCKIN_REMINDER"
        private const val REQUEST_CODE = 2026
        private const val SHOW_REQUEST_CODE = 2027
        private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}
